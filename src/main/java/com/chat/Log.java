package com.chat;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;

public class Log {

    private static final SimpleDateFormat sdf = new SimpleDateFormat("HH:mm:ss");
    private static final String LOG_FILE = "logs/server.log";

    static {
        try {
            File dir = new File("logs");
            if (!dir.exists()) dir.mkdirs();
        } catch (Exception ignored) {}
    }

    public static synchronized void info(String msg) {
        write("INFO", msg, null);
    }

    public static synchronized void error(String msg, Exception e) {
        write("ERROR", msg, e);
    }

    private static void write(String level, String msg, Exception e) {
        String formatted = "[" + sdf.format(new Date()) + "] [" + level + "] " + msg;

        System.out.println(formatted);

        try (FileWriter fw = new FileWriter(LOG_FILE, true)) {
            fw.write(formatted + "\n");
            if (e != null) fw.write(e.toString() + "\n");
        } catch (IOException ignored) {}
    }
}
