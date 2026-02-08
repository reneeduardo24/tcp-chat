package com.example.chat;


import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import com.fasterxml.jackson.databind.ObjectMapper;

public class ClientHandler implements Runnable {

    private final Socket socket;
    private final ChatServer server;
    private final ObjectMapper mapper = new ObjectMapper();

    private volatile String nick;

    private BufferedReader in;
    private BufferedWriter out;

    public ClientHandler(Socket socket, ChatServer server, String nick) {
        this.socket = socket;
        this.server = server;
        this.nick = nick;
    }

    public void send(Message msg) {
        try {
            String json = mapper.writeValueAsString(msg);
            synchronized (this) { // asegura atomicidad por conexión
                out.write(json);
                out.write("\n");
                out.flush();
            }
        } catch (IOException ignored) {
            // si falla el envío, el run() terminará cuando detecte cierre
        }
    }

    @Override
    public void run() {
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

            send(new Message("system", "server", "Bienvenido. Tu nick actual es: " + nick));
            send(new Message("system", "server", "Comandos: /nick nuevoNombre | /who | /quit"));

            String line;
            while ((line = in.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;

                // El cliente manda JSON, pero también aceptamos texto plano por si acaso.
                if (line.startsWith("{")) {
                    handleJson(line);
                } else {
                    handleText(line);
                }
            }

        } catch (IOException e) {
            // conexión caída
        } finally {
            try { socket.close(); } catch (IOException ignored) {}
            server.removeClient(nick);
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
            case "/nick" -> {
                if (parts.length < 2) {
                    send(new Message("error", "server", "Uso: /nick nuevoNombre"));
                    return;
                }
                String newNick = parts[1].trim();
                String old = nick;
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
