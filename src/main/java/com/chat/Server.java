package com.chat;
import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class Server {
    private final AtomicInteger idGenerator = new AtomicInteger(0);
    private final ConcurrentMap<Integer, ClientHandler> clients = new ConcurrentHashMap<>();
    private final SimpleDateFormat sdf = new SimpleDateFormat("HH:mm:ss");
    private final int port;
    private volatile boolean running = true;
    private final ExecutorService clientExecutor = Executors.newCachedThreadPool();

    public Server(int port) {
        this.port = port;
    }

    public void start() {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            log("Server started on port " + port);
            while (running) {
                Socket socket = serverSocket.accept();
                int clientId = idGenerator.incrementAndGet();
                ClientHandler handler = new ClientHandler(clientId, socket);
                clients.put(clientId, handler);
                clientExecutor.submit(handler);
            }
        } catch (IOException e) {
            log("Server exception: " + e);
        } finally {
            stop();
        }
    }

    public void stop() {
        running = false;
        clientExecutor.shutdownNow();
        for (ClientHandler ch : clients.values()) {
            ch.shutdown();
        }
        clients.clear();
    }

    private void log(String s) {
        System.out.println(sdf.format(new Date()) + " " + s);
    }

    private void broadcastToAll(ChatMessage msg) {
        for (ClientHandler ch : clients.values()) {
            ch.send(msg);
        }
    }

    private boolean sendPrivate(String toUsername, ChatMessage msg) {
        for (ClientHandler ch : clients.values()) {
            if (toUsername.equals(ch.getUsername())) {
                ch.send(msg);
                return true;
            }
        }
        return false;
    }

    public static void main(String[] args) {
        int portNumber = 1245;
        Server server = new Server(portNumber);
        server.start();
    }

    private class ClientHandler implements Runnable {
        private final int id;
        private final Socket socket;
        private ObjectInputStream in;
        private ObjectOutputStream out;
        private String username;
        private final String connectedSince;

        ClientHandler(int id, Socket socket) {
            this.id = id;
            this.socket = socket;
            this.connectedSince = new Date().toString();
        }

        public String getUsername() {
            return username;
        }

        public void run() {
            try {
                // Create output first to avoid deadlock with clients
                out = new ObjectOutputStream(socket.getOutputStream());
                in = new ObjectInputStream(socket.getInputStream());

                // Expect the first object to be a JOINED message or username
                Object o = in.readObject();
                if (o instanceof ChatMessage) {
                    ChatMessage cm = (ChatMessage) o;
                    if (cm.getType() == ChatMessage.Type.JOINED) {
                        this.username = cm.getMessage();
                    } else {
                        this.username = "User" + id;
                    }
                } else if (o instanceof String) {
                    // backward compatibility if client sends raw username string
                    this.username = (String) o;
                } else {
                    this.username = "User" + id;
                }

                broadcastToAll(new ChatMessage(ChatMessage.Type.JOINED, " *###* " + username + " has joined the chat room. *###* "));
                log("New connection: " + username + " (id=" + id + ")");

                while (!socket.isClosed()) {
                    Object obj = in.readObject();
                    if (!(obj instanceof ChatMessage)) continue;
                    ChatMessage cm = (ChatMessage) obj;

                    switch (cm.getType()) {
                        case MESSAGE:
                            handleMessage(cm.getMessage());
                            break;
                        case LOGOUT:
                            log(username + " requested logout.");
                            shutdown();
                            return;
                        case JOINED:
                            sendList();
                            break;
                        case TIME:
                            sendToThis(new ChatMessage(ChatMessage.Type.TIME, "The current time is: " + sdf.format(new Date())));
                            break;
                        case NOOFUSERS:
                            sendToThis(new ChatMessage(ChatMessage.Type.NOOFUSERS, "No. of connected users: " + clients.size()));
                            break;
                        case GOOGLE:
                            // instruct clients to open browser locally
                            broadcastToAll(new ChatMessage(ChatMessage.Type.GOOGLE, username + " requested to open Google."));
                            break;
                        case YOUTUBE:
                            broadcastToAll(new ChatMessage(ChatMessage.Type.YOUTUBE, username + " requested to open YouTube."));
                            break;
                        default:
                            sendToThis(new ChatMessage(ChatMessage.Type.MESSAGE, "Unknown command"));
                    }
                }
            } catch (EOFException eof) {
                log(username + " disconnected.");
            } catch (Exception e) {
                log("ClientHandler exception for id=" + id + " : " + e);
            } finally {
                shutdown();
            }
        }

        private void handleMessage(String raw) {
            // support private messages with "@username message"
            if (raw.startsWith("@")) {
                int space = raw.indexOf(' ');
                if (space > 1) {
                    String toUser = raw.substring(1, space);
                    String msg = username + " (private): " + raw.substring(space + 1);
                    boolean sent = sendPrivate(toUser, new ChatMessage(ChatMessage.Type.MESSAGE, msg));
                    if (!sent) {
                        sendToThis(new ChatMessage(ChatMessage.Type.MESSAGE, " *###* Sorry. No such user exists. *###* "));
                    }
                } else {
                    sendToThis(new ChatMessage(ChatMessage.Type.MESSAGE, "Invalid private message format."));
                }
            } else {
                String msg = username + ": " + raw;
                broadcastToAll(new ChatMessage(ChatMessage.Type.MESSAGE, msg));
            }
        }

        private void sendList() {
            StringBuilder sb = new StringBuilder();
            sb.append("List of users connected at ").append(sdf.format(new Date())).append("\n");
            int i = 1;
            for (ClientHandler ch : clients.values()) {
                sb.append(i++).append(") ").append(ch.getUsername()).append(" since ").append(ch.connectedSince).append("\n");
            }
            sendToThis(new ChatMessage(ChatMessage.Type.MESSAGE, sb.toString()));
        }

        public void send(ChatMessage msg) {
            sendToThis(msg);
        }

        private void sendToThis(ChatMessage msg) {
            synchronized (this) {
                try {
                    out.writeObject(msg);
                    out.flush();
                } catch (IOException e) {
                    log("Failed to send to " + username + ": " + e);
                    shutdown();
                }
            }
        }

        public void shutdown() {
            try {
                if (!socket.isClosed()) socket.close();
            } catch (IOException ignored) {}
            try {
                if (in != null) in.close();
            } catch (IOException ignored) {}
            try {
                if (out != null) out.close();
            } catch (IOException ignored) {}

            clients.remove(id);
            broadcastToAll(new ChatMessage(ChatMessage.Type.MESSAGE, " *###* " + username + " has left the chat room. *###* "));
            log("Closed connection for " + username + " (id=" + id + ")");
        }
    }
}
