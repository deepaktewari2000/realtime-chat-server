package com.chat;

import java.io.Serializable;

public class ChatMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Type {
        REGISTER,
        LOGIN,
        JOINED,
        MESSAGE,
        LOGOUT,
        TIME,
        NOOFUSERS,
        GOOGLE,
        YOUTUBE
    }

    private final Type type;
    private final String message;

    public ChatMessage(Type type, String message) {
        this.type = type;
        this.message = message;
    }

    public Type getType() {
        return type;
    }

    public String getMessage() {
        return message;
    }
}
