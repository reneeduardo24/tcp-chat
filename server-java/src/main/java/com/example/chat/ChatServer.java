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
 *   y operaciones de administración (listado de usuarios, desconexión).
 *
 * Modelo de concurrencia:
 * - Un hilo principal acepta conexiones (accept loop).
 * - Un hilo por cliente gestiona I/O con ese cliente.
 * - Para compartir el estado (clientes conectados), se utiliza {@link ConcurrentHashMap}.
 */
public class ChatServer {
    private final int port;
    private final ConcurrentHashMap<String, ClientHandler> clientsByNick = new ConcurrentHashMap<>();
    private final AtomicInteger counter = new AtomicInteger(0);

    /**
     * Construye un servidor asociado a un puerto específico.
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
     * Se utiliza para notificaciones como conexión/desconexión o cambios de nick.
     */
    public void broadcastSystem(String text) {
        Message msg = new Message("system", "server", text);
        for (ClientHandler ch : clientsByNick.values()) {
            ch.send(msg);
        }
    }
}
