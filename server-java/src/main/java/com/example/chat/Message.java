package com.example.chat;

public class Message {
    public String type;   // "chat", "system", "cmd", "error"
    public String from;   // nickname
    public String text;   // content
    public String data;   // optional extra

    public Message() {}

    public Message(String type, String from, String text) {
        this.type = type;
        this.from = from;
        this.text = text;
    }
}
