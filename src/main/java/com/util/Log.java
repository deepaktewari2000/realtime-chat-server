package com.chat.util;

import java.text.SimpleDateFormat;
import java.util.Date;

public class Log {
    private static final SimpleDateFormat sdf = new SimpleDateFormat("HH:mm:ss");

    public static void info(String msg) {
        System.out.println("[" + sdf.format(new Date()) + "] " + msg);
    }

    public static void error(String msg, Exception e) {
        System.err.println("[" + sdf.format(new Date()) + "] ERROR: " + msg);
        if (e != null) e.printStackTrace();
    }
}
