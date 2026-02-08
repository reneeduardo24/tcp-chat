package com.example.chat;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class ChatServer {

    private final int port;
    private final ConcurrentHashMap<String, ClientHandler> clientsByNick = new ConcurrentHashMap<>();
    private final AtomicInteger counter = new AtomicInteger(0);

    public ChatServer(int port) {
        this.port = port;
    }

    public static void main(String[] args) throws Exception {
        int port = 5000;
        if (args.length >= 1) port = Integer.parseInt(args[0]);

        ChatServer server = new ChatServer(port);
        server.start();
    }

    public void start() throws IOException {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("[SERVER] Escuchando en puerto " + port);

            while (true) {
                Socket socket = serverSocket.accept();
                String nick = "user" + counter.incrementAndGet();

                ClientHandler handler = new ClientHandler(socket, this, nick);
                if (clientsByNick.putIfAbsent(nick, handler) != null) {
                    socket.close();
                    continue;
                }

                new Thread(handler, "client-" + nick).start();
                broadcastSystem(nick + " se ha conectado.");
            }
        }
    }

    public boolean changeNick(String oldNick, String newNick, ClientHandler handler) {
        if (newNick == null || newNick.isBlank()) return false;
        if (!newNick.matches("[a-zA-Z0-9_\\-]{3,20}")) return false;

        // Reserva newNick si está libre
        ClientHandler existing = clientsByNick.putIfAbsent(newNick, handler);
        if (existing != null) return false;

        // Libera oldNick y actualiza
        clientsByNick.remove(oldNick);
        broadcastSystem(oldNick + " ahora es " + newNick);
        return true;
    }

    public void removeClient(String nick) {
        clientsByNick.remove(nick);
        broadcastSystem(nick + " se ha desconectado.");
    }

    public void broadcastChat(String from, String text) {
        Message msg = new Message("chat", from, text);
        for (ClientHandler ch : clientsByNick.values()) {
            ch.send(msg);
        }
    }

    public void broadcastSystem(String text) {
        Message msg = new Message("system", "server", text);
        for (ClientHandler ch : clientsByNick.values()) {
            ch.send(msg);
        }
    }

    public String listUsers() {
        return String.join(", ", clientsByNick.keySet());
    }
}
