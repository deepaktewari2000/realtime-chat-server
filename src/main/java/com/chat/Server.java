package com.chat;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class Server {

    private final int port = 1245;
    private boolean running = true;

    private final Map<Integer, ClientHandler> clients = new ConcurrentHashMap<>();
    private final ExecutorService pool = Executors.newFixedThreadPool(50);

    public void start() {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            Log.info("Server started on port " + port);

            while (running) {
                Socket socket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(socket);
                clients.put(handler.id, handler);
                pool.execute(handler);
            }

        } catch (Exception e) {
            Log.error("Server failed", e);
        }
    }

    private void broadcast(ChatMessage msg) {
        clients.values().forEach(c -> c.send(msg));
    }

    private class ClientHandler implements Runnable {

        private static int ID_GEN = 0;
        private final int id;
        private final Socket socket;

        private ObjectInputStream in;
        private ObjectOutputStream out;
        private String username;

        ClientHandler(Socket socket) {
            this.id = ++ID_GEN;
            this.socket = socket;
        }

        @Override
        public void run() {
            try {

                out = new ObjectOutputStream(socket.getOutputStream());
                in  = new ObjectInputStream(socket.getInputStream());

                ChatMessage first = (ChatMessage) in.readObject();
                String[] parts = first.getMessage().split(":");

                if (parts.length != 2) {
                    send(new ChatMessage(ChatMessage.Type.MESSAGE, "Invalid format."));
                    disconnect();
                    return;
                }

                String user = parts[0];
                String pass = parts[1];

                // REGISTER
                if (first.getType() == ChatMessage.Type.REGISTER) {

                    if (UserStore.register(user, pass)) {
                        send(new ChatMessage(ChatMessage.Type.MESSAGE,
                                "Registration successful! Please login again."));
                    } else {
                        send(new ChatMessage(ChatMessage.Type.MESSAGE,
                                "Username already exists."));
                    }

                    disconnect();
                    return;
                }

                // LOGIN
                if (!UserStore.isValid(user, pass)) {
                    send(new ChatMessage(ChatMessage.Type.MESSAGE, "Invalid login!"));
                    disconnect();
                    return;
                }

                this.username = user;

                send(new ChatMessage(ChatMessage.Type.MESSAGE,
                        "Login successful! Welcome " + username));

                broadcast(new ChatMessage(ChatMessage.Type.MESSAGE,
                        " *###* " + username + " joined the chat *###* "));

                Log.info(username + " logged in.");

                // MAIN LOOP
                while (true) {

                    ChatMessage msg = (ChatMessage) in.readObject();

                    switch (msg.getType()) {

                        case MESSAGE:
                            broadcast(new ChatMessage(ChatMessage.Type.MESSAGE,
                                    username + ": " + msg.getMessage()));
                            break;

                        case TIME:
                            send(new ChatMessage(ChatMessage.Type.MESSAGE,
                                    "Current time: " + new Date()));
                            break;

                        case NOOFUSERS:
                            send(new ChatMessage(ChatMessage.Type.MESSAGE,
                                    "Connected users: " + clients.size()));
                            break;

                        case GOOGLE:
                            broadcast(new ChatMessage(ChatMessage.Type.GOOGLE, username));
                            break;

                        case YOUTUBE:
                            broadcast(new ChatMessage(ChatMessage.Type.YOUTUBE, username));
                            break;

                        case LOGOUT:
                            disconnect();
                            return;
                    }
                }

            } catch (Exception e) {
                disconnect();
            }
        }

        void send(ChatMessage msg) {
            try {
                out.writeObject(msg);
                out.flush();
            } catch (Exception ignored) {}
        }

        void disconnect() {
            try { socket.close(); } catch (Exception ignored) {}

            clients.remove(id);

            if (username != null) {
                broadcast(new ChatMessage(ChatMessage.Type.MESSAGE,
                        " *###* " + username + " left the chat *###* "));
                Log.info(username + " disconnected.");
            }
        }
    }

    public static void main(String[] args) {
        new Server().start();
    }
}
