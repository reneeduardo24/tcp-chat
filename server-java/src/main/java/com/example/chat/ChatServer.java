package com.example.chat;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Clase ChatServer.
 *
 * Implementa el servidor del sistema de chat sobre TCP.
 * El servidor:
 * - Abre un {@link ServerSocket} en un puerto configurable.
 * - Acepta conexiones entrantes de clientes.
 * - Asigna un nickname por defecto a cada cliente conectado.
 * - Crea un hilo por cliente mediante {@link ClientHandler} para soportar concurrencia.
 * - Mantiene un registro concurrente de clientes conectados para realizar broadcast
 *   y operaciones de administración (cambio de nick, listado de usuarios, desconexión).
 *
 * Modelo de concurrencia:
 * - Un hilo principal acepta conexiones (accept loop).
 * - Un hilo por cliente gestiona I/O con ese cliente.
 * - Para compartir el estado (clientes conectados), se utiliza {@link ConcurrentHashMap}.
 */
public class ChatServer {

    /** Puerto TCP donde el servidor escucha conexiones entrantes. */
    private final int port;

    /**
     * Estructura concurrente de clientes conectados, indexada por nickname.
     * Permite:
     * - Broadcast a todos los clientes (iterando values()).
     * - Validación de unicidad de nickname mediante putIfAbsent.
     */
    private final ConcurrentHashMap<String, ClientHandler> clientsByNick = new ConcurrentHashMap<>();

    /**
     * Contador atómico para generar nicknames únicos por defecto (user1, user2, ...).
     * AtomicInteger evita condiciones de carrera al incrementar desde múltiples hilos.
     */
    private final AtomicInteger counter = new AtomicInteger(0);

    /**
     * Construye un servidor asociado a un puerto específico.
     *
     * @param port puerto TCP para escuchar conexiones
     */
    public ChatServer(int port) {
        this.port = port;
    }

    /**
     * Punto de entrada del servidor.
     *
     * Permite pasar el puerto como primer argumento:
     * - Sin argumentos: usa 5000
     * - Con argumento: usa el puerto indicado
     *
     * @param args argumentos de línea de comandos
     * @throws Exception si ocurre un error no manejado al iniciar
     */
    public static void main(String[] args) throws Exception {
        int port = 5000;
        if (args.length >= 1) port = Integer.parseInt(args[0]);

        ChatServer server = new ChatServer(port);
        server.start();
    }

    /**
     * Inicia el servidor TCP:
     * - Crea el ServerSocket en el puerto configurado.
     * - Acepta conexiones de manera indefinida.
     * - Por cada conexión:
     *   1) Asigna un nickname por defecto.
     *   2) Registra el cliente en el mapa concurrente.
     *   3) Inicia un hilo para manejar la comunicación con ese cliente.
     *   4) Notifica al resto de usuarios con un mensaje del sistema.
     *
     * @throws IOException si hay un fallo de I/O al abrir el socket o aceptar conexiones
     */
    public void start() throws IOException {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("[SERVER] Escuchando en puerto " + port);

            // Bucle principal: acepta conexiones continuamente
            while (true) {
                Socket socket = serverSocket.accept();
                String nick = "user" + counter.incrementAndGet();

                // Crea el handler para este cliente y lo registra
                ClientHandler handler = new ClientHandler(socket, this, nick);
                if (clientsByNick.putIfAbsent(nick, handler) != null) {
                    // Caso improbable: colisión de nick (protección defensiva)
                    socket.close();
                    continue;
                }

                // Hilo por cliente: permite que múltiples clientes se atiendan concurrentemente
                new Thread(handler, "client-" + nick).start();

                // Notifica al resto de clientes conectados
                broadcastSystem(nick + " se ha conectado.");
            }
        }
    }

    /**
     * Solicita el cambio de nickname para un cliente.
     *
     * Reglas:
     * - No se aceptan nicks nulos o vacíos.
     * - Solo se permiten caracteres alfanuméricos, guion y guion bajo.
     * - Longitud: 3 a 20 caracteres.
     * - El nuevo nick debe ser único: se reserva con putIfAbsent (operación atómica).
     *
     * Si el cambio es válido:
     * - Se registra el handler con el nuevo nick.
     * - Se elimina la entrada del nick anterior.
     * - Se notifica al sistema.
     *
     * @param oldNick nickname actual del cliente
     * @param newNick nickname solicitado
     * @param handler referencia al handler del cliente (asociado a la conexión)
     * @return true si el cambio se realizó; false si fue inválido u ocupado
     */
    public boolean changeNick(String oldNick, String newNick, ClientHandler handler) {
        if (newNick == null || newNick.isBlank()) return false;
        if (!newNick.matches("[a-zA-Z0-9_\\-]{3,20}")) return false;

        // Reserva newNick si está libre (atómico en ConcurrentHashMap)
        ClientHandler existing = clientsByNick.putIfAbsent(newNick, handler);
        if (existing != null) return false;

        // Libera oldNick y notifica el cambio
        clientsByNick.remove(oldNick);
        broadcastSystem(oldNick + " ahora es " + newNick);
        return true;
    }

    /**
     * Elimina a un cliente del registro del servidor.
     * Se invoca típicamente cuando un {@link ClientHandler} detecta cierre de conexión.
     *
     * @param nick nickname del cliente a remover
     */
    public void removeClient(String nick) {
        clientsByNick.remove(nick);
        broadcastSystem(nick + " se ha desconectado.");
    }

    /**
     * Difunde un mensaje de chat a todos los clientes conectados.
     *
     * @param from nickname del emisor
     * @param text contenido del mensaje
     */
    public void broadcastChat(String from, String text) {
        Message msg = new Message("chat", from, text);
        for (ClientHandler ch : clientsByNick.values()) {
            ch.send(msg);
        }
    }

    /**
     * Difunde un mensaje del sistema a todos los clientes conectados.
     * Se utiliza para notificaciones como conexión/desconexión o cambios de nick.
     *
     * @param text contenido del mensaje del sistema
     */
    public void broadcastSystem(String text) {
        Message msg = new Message("system", "server", text);
        for (ClientHandler ch : clientsByNick.values()) {
            ch.send(msg);
        }
    }

    /**
     * Devuelve un listado de usuarios conectados (nicknames) como texto.
     *
     * @return lista de nicknames separada por comas
     */
    public String listUsers() {
        return String.join(", ", clientsByNick.keySet());
    }
}
