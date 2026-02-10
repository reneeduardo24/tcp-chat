package com.example.chat;

/**
 * Clase Message.
 *
 * Representa una unidad básica de comunicación entre el servidor y los clientes
 * dentro del sistema de chat TCP. Los mensajes se intercambian utilizando el
 * formato JSON y cada instancia de esta clase es serializada/deserializada
 * durante la comunicación.
 *
 * Un mensaje puede ser de distintos tipos, como mensajes de chat, mensajes
 * del sistema, comandos o mensajes de error.
 */
public class Message {

    public String type;

    public String from;

    public String text;

    public String data;


    public Message() {}

    public Message(String type, String from, String text) {
        this.type = type;
        this.from = from;
        this.text = text;
    }
}
