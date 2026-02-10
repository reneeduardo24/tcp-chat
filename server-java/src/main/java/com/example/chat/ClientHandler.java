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
 * - Cerrar recursos al finalizar la conexión.
 */
public class ClientHandler implements Runnable {

    /** Socket TCP asociado a este cliente. */
    private final Socket socket;

    /** Referencia al servidor para operaciones globales (broadcast). */
    private final ChatServer server;

    /** Serializador/deserializador JSON. */
    private final ObjectMapper mapper = new ObjectMapper();

    private volatile String nick;

    private BufferedReader in;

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

    public void send(Message msg) {
        try {
            String json = mapper.writeValueAsString(msg);
            synchronized (this) { // Asegura atomicidad por conexión (un mensaje completo por write)
                out.write(json);
                out.write("\n");
                out.flush();
            }
        } catch (IOException ignored) {
            // Si falla el envío, lo más probable es que el cliente ya cerró la conexión.
        }
    }

    /**
     * Lógica principal del hilo del cliente.
     *
     * - Inicializa streams.
     * - Envía mensajes de bienvenida.
     * - Lee líneas del cliente hasta que la conexión se cierre.
     * - Finalmente, cierra el socket.
     */
    @Override
    public void run() {
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

            // Mensajes iniciales al cliente (modo chat básico: sin /nick, /who)
            send(new Message("system", "server", "Bienvenido. Tu nick actual es: " + nick));
            send(new Message("system", "server", "Comandos: /quit"));

            String line;
            while ((line = in.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;

                // El cliente normalmente envía JSON.
                if (line.startsWith("{")) {
                    handleJson(line);
                } else {
                    handleText(line);
                }
            }

        } catch (IOException e) {
            // Conexión caída o cierre del cliente.
        } finally {
            // Limpieza: cerrar socket (ChatServer ya no expone removeClient en tu versión)
            try { socket.close(); } catch (IOException ignored) {}
        }
    }

    private void handleText(String line) {
        if (line.startsWith("/")) {
            handleCommand(line);
            return;
        }
        server.broadcastChat(nick, line);
    }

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
            send(new Message("error", "server", "JSON inválido"));
        }
    }

    private void handleCommand(String raw) {
        String[] parts = raw.trim().split("\\s+", 2);
        String cmd = parts[0];

        switch (cmd) {
            case "/quit" -> {
                send(new Message("system", "server", "Cerrando conexión."));
                try { socket.close(); } catch (IOException ignored) {}
            }
            default -> send(new Message("error", "server", "Comando no reconocido: " + cmd));
        }
    }
}
