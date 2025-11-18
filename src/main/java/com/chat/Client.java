package com.chat;

import java.io.*;
import java.net.*;
import java.util.Scanner;
import java.awt.Desktop;
import java.net.URI;

public class Client {

    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;

    private final String server;
    private final int port;
    private final String username;
    private final String password;
    private final int choice;   // 1 = login, 2 = register

    public Client(String server, int port, String username, String password, int choice) {
        this.server = server;
        this.port = port;
        this.username = username;
        this.password = password;
        this.choice = choice;
    }

    public boolean start() {
        try {
            socket = new Socket(server, port);
            Log.info("Connected to server");

            out = new ObjectOutputStream(socket.getOutputStream());
            in  = new ObjectInputStream(socket.getInputStream());

            ChatMessage.Type type = (choice == 2)
                    ? ChatMessage.Type.REGISTER
                    : ChatMessage.Type.LOGIN;

            out.writeObject(new ChatMessage(type, username + ":" + password));
            out.flush();

        } catch (Exception e) {
            Log.error("Connection error", e);
            return false;
        }

        new ServerListener().start();
        return true;
    }

    public void send(ChatMessage msg) {
        try {
            out.writeObject(msg);
            out.flush();
        } catch (Exception e) {
            Log.error("Send failed", e);
        }
    }

    private class ServerListener extends Thread {
        public void run() {
            try {
                while (true) {
                    ChatMessage msg = (ChatMessage) in.readObject();
                    String text = msg.getMessage();

                    switch (msg.getType()) {

                        case GOOGLE:
                            open("https://www.google.com");
                            break;

                        case YOUTUBE:
                            open("https://www.youtube.com");
                            break;

                        default:
                            System.out.println(text);

                            // 🔥 Exit on registration OR invalid login 🔥
                            if (text.contains("Registration successful")
                                    || text.contains("already exists")
                                    || text.contains("Invalid login")) {

                                Log.info("Exiting client after server message.");
                                try { socket.close(); } catch (Exception ignored) {}
                                System.exit(0);
                            }
                    }
                }
            } catch (Exception e) {
                Log.error("Server disconnected", e);
            }
        }
    }

    private void open(String url) {
        try { Desktop.getDesktop().browse(new URI(url)); }
        catch (Exception ignored) {}
    }

    public static void main(String[] args) {

        Scanner sc = new Scanner(System.in);

        System.out.println("1) Login");
        System.out.println("2) Register");
        System.out.print("Choose: ");

        int choice = Integer.parseInt(sc.nextLine());

        System.out.print("Username: ");
        String user = sc.nextLine();

        System.out.print("Password: ");
        String pass = sc.nextLine();

        Client client = new Client("localhost", 1245, user, pass, choice);
        if (!client.start()) return;

        while (true) {
            System.out.print("> ");
            String msg = sc.nextLine();

            if (msg.equalsIgnoreCase("LOGOUT")) {
                client.send(new ChatMessage(ChatMessage.Type.LOGOUT, ""));
                break;
            }

            switch (msg.toUpperCase()) {
                case "JOINED":
                    client.send(new ChatMessage(ChatMessage.Type.JOINED, ""));
                    break;
                case "TIME":
                    client.send(new ChatMessage(ChatMessage.Type.TIME, ""));
                    break;
                case "NOOFUSERS":
                    client.send(new ChatMessage(ChatMessage.Type.NOOFUSERS, ""));
                    break;
                case "GOOGLE":
                    client.send(new ChatMessage(ChatMessage.Type.GOOGLE, ""));
                    break;
                case "YOUTUBE":
                    client.send(new ChatMessage(ChatMessage.Type.YOUTUBE, ""));
                    break;
                default:
                    client.send(new ChatMessage(ChatMessage.Type.MESSAGE, msg));
            }
        }

        sc.close();
    }
}
