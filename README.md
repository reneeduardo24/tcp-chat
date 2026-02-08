# Chat TCP Concurrente  
Servidor en Java – Cliente en JavaScript (Node.js)

## Descripción general

Este proyecto implementa un sistema de mensajería instantánea (chat) utilizando el protocolo **TCP**.  
El sistema está compuesto por dos aplicaciones desarrolladas en **lenguajes distintos**, cumpliendo el requisito de interoperabilidad:

- **Servidor**: Java (manejo concurrente mediante hilos).
- **Cliente**: JavaScript (Node.js).

El servidor soporta múltiples clientes conectados simultáneamente y realiza difusión (broadcast) de mensajes entre ellos.

---

## Tecnologías utilizadas

- Java 20  
- Maven  
- Node.js 18+  
- TCP/IP  
- JSON (formato de mensajes)

---

## Estructura del proyecto

```text
tcp-chat/
│
├── server-java/
│   ├── pom.xml
│   └── src/main/java/com/example/chat/
│       ├── ChatServer.java
│       ├── ClientHandler.java
│       └── Message.java
│
├── client-node/
│   ├── package.json
│   └── src/
│       └── client.js
│
├── .gitignore
└── README.md
