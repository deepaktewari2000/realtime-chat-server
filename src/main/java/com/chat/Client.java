package com.chat;
import java.net.*;
import java.io.*;
import java.util.*;
import java.awt.Desktop;
import java.net.URI;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

public class Client {
    private final ObjectOutputStream sOutput;
    private final ObjectInputStream sInput;
    private final Socket socket;
    private final String server;
    private final int port;
    private String username;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public Client(String server, int port, String username) throws IOException {
        this.server = server;
        this.port = port;
        this.username = username;

        this.socket = new Socket(server, port);

        // IMPORTANT: create ObjectOutputStream first to avoid deadlock with ObjectInputStream
        this.sOutput = new ObjectOutputStream(socket.getOutputStream());
        this.sInput = new ObjectInputStream(socket.getInputStream());
    }

    public String getUsername() {
        return username;
    }

    private void display(String msg) {
        System.out.println(msg);
    }

    public void start() {
        display("Connected to " + server + ":" + port);
        // start listener
        executor.submit(this::listenFromServer);

        // send initial username as a JOINED message
        try {
            sendMsg(new ChatMessage(ChatMessage.Type.JOINED, username));
        } catch (IOException e) {
            display("Failed to send join message: " + e);
            shutdown();
        }
    }

    public void sendMsg(ChatMessage msg) throws IOException {
        synchronized (sOutput) {
            sOutput.writeObject(msg);
            sOutput.flush();
        }
    }

    private void listenFromServer() {
        try {
            while (!socket.isClosed()) {
                Object obj = sInput.readObject();
                if (!(obj instanceof ChatMessage)) {
                    display("Received unknown object: " + obj);
                    continue;
                }
                ChatMessage cm = (ChatMessage) obj;
                handleServerMessage(cm);
            }
        } catch (EOFException eof) {
            display("Connection closed by server.");
        } catch (Exception e) {
            display("Connection error: " + e);
        } finally {
            shutdown();
        }
    }

    private void handleServerMessage(ChatMessage cm) {
        switch (cm.getType()) {
            case MESSAGE:
            case JOINED:
                System.out.println(cm.getMessage());
                break;
            case TIME:
            case NOOFUSERS:
                System.out.println(cm.getMessage());
                break;
            case GOOGLE:
                System.out.println("Server asked to open Google. Opening locally...");
                openBrowser("https://www.google.com");
                break;
            case YOUTUBE:
                System.out.println("Server asked to open YouTube. Opening locally...");
                openBrowser("https://www.youtube.com");
                break;
            case LOGOUT:
                System.out.println("Received server LOGOUT. Closing.");
                shutdown();
                break;
            default:
                System.out.println("Unhandled message: " + cm);
        }
        System.out.print("> ");
    }

    private void openBrowser(String url) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(new URI(url));
            } else {
                System.out.println("Desktop is not supported on this platform.");
            }
        } catch (Exception e) {
            System.out.println("Failed to open browser: " + e);
        }
    }

    public void shutdown() {
        try {
            socket.close();
        } catch (Exception ignored) {}
        try {
            sInput.close();
        } catch (Exception ignored) {}
        try {
            sOutput.close();
        } catch (Exception ignored) {}
        executor.shutdownNow();
    }

    public static void main(String[] args) {
        int portNumber = 1245;
        String serverAddress = "localhost";
        Scanner sc = new Scanner(System.in);

        System.out.println("Enter the username: ");
        String userName = sc.nextLine();

        Client client;
        try {
            client = new Client(serverAddress, portNumber, userName);
        } catch (IOException e) {
            System.out.println("Unable to connect to server: " + e);
            sc.close();
            return;
        }

        client.start();

        System.out.println("\nWelcome to the ChatBox.");
        System.out.println("Commands:");
        System.out.println(" - Type a message and press enter to broadcast.");
        System.out.println(" - @username message  -> direct message.");
        System.out.println(" - JOINED  -> list users.");
        System.out.println(" - LOGOUT  -> logout.");
        System.out.println(" - TIME, NOOFUSERS, GOOGLE, YOUTUBE");

        while (true) {
            System.out.print("> ");
            String msg = sc.nextLine();
            try {
                if (msg.equalsIgnoreCase("LOGOUT")) {
                    client.sendMsg(new ChatMessage(ChatMessage.Type.LOGOUT, ""));
                    break;
                } else if (msg.equalsIgnoreCase("JOINED")) {
                    client.sendMsg(new ChatMessage(ChatMessage.Type.JOINED, ""));
                } else if (msg.equalsIgnoreCase("TIME")) {
                    client.sendMsg(new ChatMessage(ChatMessage.Type.TIME, ""));
                } else if (msg.equalsIgnoreCase("NOOFUSERS")) {
                    client.sendMsg(new ChatMessage(ChatMessage.Type.NOOFUSERS, ""));
                } else if (msg.equalsIgnoreCase("GOOGLE")) {
                    client.sendMsg(new ChatMessage(ChatMessage.Type.GOOGLE, ""));
                } else if (msg.equalsIgnoreCase("YOUTUBE")) {
                    client.sendMsg(new ChatMessage(ChatMessage.Type.YOUTUBE, ""));
                } else {
                    client.sendMsg(new ChatMessage(ChatMessage.Type.MESSAGE, msg));
                }
            } catch (IOException e) {
                System.out.println("Failed to send message: " + e);
                break;
            }
        }

        sc.close();
        client.shutdown();
    }
}
