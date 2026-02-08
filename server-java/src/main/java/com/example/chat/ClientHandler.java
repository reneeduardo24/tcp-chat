package com.example.chat;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Clase ClientHandler.
 *
 * Maneja la comunicación con un cliente conectado al servidor de chat TCP.
 * Cada instancia de esta clase se ejecuta en un hilo independiente (un hilo por cliente),
 * permitiendo concurrencia: múltiples clientes pueden enviar/recibir mensajes
 * simultáneamente sin bloquear el servidor principal.
 *
 * Responsabilidades principales:
 * - Inicializar streams de entrada/salida del socket.
 * - Recibir mensajes del cliente (JSON por línea o texto plano).
 * - Interpretar mensajes de chat y comandos.
 * - Enviar respuestas y notificaciones al cliente (en formato JSON NDJSON).
 * - Cerrar recursos y notificar al servidor cuando el cliente se desconecta.
 */
public class ClientHandler implements Runnable {

    /** Socket TCP asociado a este cliente. */
    private final Socket socket;

    /** Referencia al servidor para operaciones globales (broadcast, listado de usuarios, etc.). */
    private final ChatServer server;

    /** Serializador/deserializador JSON. */
    private final ObjectMapper mapper = new ObjectMapper();

    /**
     * Nickname actual del cliente.
     * volatile: asegura visibilidad entre hilos (por ejemplo, si el servidor lo actualiza).
     */
    private volatile String nick;

    /** Lector de texto por líneas (UTF-8) desde el socket. */
    private BufferedReader in;

    /** Escritor de texto por líneas (UTF-8) hacia el socket. */
    private BufferedWriter out;

    /**
     * Crea un manejador para un cliente conectado.
     *
     * @param socket socket TCP ya aceptado por el servidor
     * @param server instancia del servidor para operaciones compartidas
     * @param nick nickname asignado inicialmente al cliente
     */
    public ClientHandler(Socket socket, ChatServer server, String nick) {
        this.socket = socket;
        this.server = server;
        this.nick = nick;
    }

    /**
     * Envía un mensaje al cliente asociado a este handler.
     *
     * La escritura está sincronizada por instancia para evitar intercalado de mensajes
     * cuando múltiples hilos intenten escribir al mismo socket (por ejemplo, broadcast).
     *
     * @param msg mensaje a enviar (se serializa a JSON y se termina con salto de línea)
     */
    public void send(Message msg) {
        try {
            String json = mapper.writeValueAsString(msg);
            synchronized (this) { // Asegura atomicidad por conexión (un mensaje completo por write)
                out.write(json);
                out.write("\n");
                out.flush();
            }
        } catch (IOException ignored) {
            // Si falla el envío, lo más probable es que el cliente ya cerró la conexión;
            // el bucle de lectura terminará y se ejecutará la limpieza en finally.
        }
    }

    /**
     * Lógica principal del hilo del cliente.
     *
     * - Inicializa streams.
     * - Envía mensajes de bienvenida y ayuda.
     * - Lee líneas del cliente hasta que la conexión se cierre.
     * - Decide si procesa JSON o texto plano.
     * - Finalmente, cierra el socket y notifica al servidor la desconexión.
     */
    @Override
    public void run() {
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

            // Mensajes iniciales al cliente
            send(new Message("system", "server", "Bienvenido. Tu nick actual es: " + nick));
            send(new Message("system", "server", "Comandos: /nick nuevoNombre | /who | /quit"));

            String line;
            while ((line = in.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;

                // El cliente normalmente envía JSON (NDJSON). Se acepta texto plano como compatibilidad.
                if (line.startsWith("{")) {
                    handleJson(line);
                } else {
                    handleText(line);
                }
            }

        } catch (IOException e) {
            // Conexión caída o cierre abrupto del cliente (no es un error recuperable en este contexto).
        } finally {
            // Limpieza: cerrar socket y remover cliente del servidor
            try { socket.close(); } catch (IOException ignored) {}
            server.removeClient(nick);
        }
    }

    /**
     * Procesa una línea de texto plano.
     *
     * Si la línea inicia con "/", se interpreta como comando.
     * En caso contrario, se difunde como mensaje de chat.
     *
     * @param line línea recibida del cliente
     */
    private void handleText(String line) {
        if (line.startsWith("/")) {
            handleCommand(line);
            return;
        }
        server.broadcastChat(nick, line);
    }

    /**
     * Procesa una línea en formato JSON.
     *
     * Se espera que el JSON represente un objeto {@link Message}.
     * Se soportan tipos principales:
     * - "chat": difunde el mensaje al chat
     * - "cmd": ejecuta un comando
     *
     * @param jsonLine línea JSON recibida del cliente
     */
    private void handleJson(String jsonLine) {
        try {
            Message msg = mapper.readValue(jsonLine, Message.class);
            if (msg == null || msg.type == null) return;

            switch (msg.type) {
                case "chat" -> server.broadcastChat(nick, msg.text == null ? "" : msg.text);
                case "cmd"  -> handleCommand(msg.text == null ? "" : msg.text);
                default     -> send(new Message("error", "server", "type no soportado: " + msg.type));
            }
        } catch (Exception e) {
            // Cualquier excepción aquí implica JSON mal formado o incompatible
            send(new Message("error", "server", "JSON inválido"));
        }
    }

    /**
     * Interpreta y ejecuta comandos enviados por el cliente.
     *
     * Comandos soportados:
     * - /nick nuevoNombre : solicita cambio de nickname
     * - /who              : lista usuarios conectados
     * - /quit             : cierra la conexión del cliente
     *
     * @param raw comando en texto (puede venir del modo texto o desde un Message de tipo "cmd")
     */
    private void handleCommand(String raw) {
        String[] parts = raw.trim().split("\\s+", 2);
        String cmd = parts[0];

        switch (cmd) {
            case "/nick" -> {
                if (parts.length < 2) {
                    send(new Message("error", "server", "Uso: /nick nuevoNombre"));
                    return;
                }
                String newNick = parts[1].trim();
                String old = nick;

                // Delegamos al servidor la validación y actualización del diccionario de usuarios
                boolean ok = server.changeNick(old, newNick, this);
                if (ok) {
                    nick = newNick;
                    send(new Message("system", "server", "Nick actualizado a: " + nick));
                } else {
                    send(new Message("error", "server", "No se pudo cambiar nick (ocupado o inválido)."));
                }
            }
            case "/who" -> send(new Message("system", "server", "Usuarios: " + server.listUsers()));
            case "/quit" -> {
                send(new Message("system", "server", "Cerrando conexión."));
                try { socket.close(); } catch (IOException ignored) {}
            }
            default -> send(new Message("error", "server", "Comando no reconocido: " + cmd));
        }
    }
}
