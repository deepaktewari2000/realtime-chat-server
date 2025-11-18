package com.chat;

import java.io.*;
import java.util.HashMap;
import java.util.Map;

public class UserStore {

    private static final String DB_FILE = "data/users.db";
    private static final Map<String, String> users = new HashMap<>();

    static {
        loadUsers();
    }

    private static void loadUsers() {
        try {
            File file = new File(DB_FILE);
            if (!file.exists()) {
                file.getParentFile().mkdirs();
                file.createNewFile();
                return;
            }

            BufferedReader br = new BufferedReader(new FileReader(file));
            String line;

            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] parts = line.split("=");
                if (parts.length == 2) {
                    users.put(parts[0], parts[1]);
                }
            }

            br.close();

        } catch (Exception e) {
            Log.error("Failed to load users", e);
        }
    }

    private static void saveUser(String username, String password) {
        try (FileWriter fw = new FileWriter(DB_FILE, true)) {
            fw.write(username + "=" + password + "\n");
        } catch (Exception e) {
            Log.error("Failed to save user", e);
        }
    }

    public static synchronized boolean register(String username, String password) {
        if (users.containsKey(username)) return false;
        users.put(username, password);
        saveUser(username, password);
        return true;
    }

    public static boolean isValid(String username, String password) {
        return users.containsKey(username) &&
                users.get(username).equals(password);
    }
}
