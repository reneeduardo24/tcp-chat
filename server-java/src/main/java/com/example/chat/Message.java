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

    /**
     * Tipo de mensaje.
     * Valores esperados:
     * - "chat": mensaje enviado por un usuario al chat
     * - "system": mensaje generado por el servidor
     * - "cmd": comando enviado por el cliente
     * - "error": mensaje de error
     */
    public String type;

    /**
     * Identificador del emisor del mensaje.
     * Generalmente corresponde al nickname del usuario o "server".
     */
    public String from;

    /**
     * Contenido principal del mensaje.
     * En mensajes de tipo "chat" representa el texto enviado por el usuario.
     */
    public String text;

    /**
     * Campo adicional opcional para información extra.
     * Puede utilizarse para extender el protocolo sin modificar la estructura
     * básica del mensaje.
     */
    public String data;

    /**
     * Constructor vacío.
     *
     * Requerido para la deserialización automática desde JSON
     * (por ejemplo, mediante bibliotecas como Jackson).
     */
    public Message() {}

    /**
     * Constructor que inicializa los campos principales del mensaje.
     *
     * @param type tipo de mensaje
     * @param from emisor del mensaje
     * @param text contenido del mensaje
     */
    public Message(String type, String from, String text) {
        this.type = type;
        this.from = from;
        this.text = text;
    }
}
