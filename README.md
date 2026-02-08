# Chat TCP Concurrente  
Servidor en Java · Cliente en Node.js

---

## Descripción general

Este proyecto implementa un **sistema de chat concurrente** utilizando el protocolo **TCP**.  
El sistema está compuesto por dos aplicaciones desarrolladas en **lenguajes distintos**, cumpliendo el requisito de interoperabilidad:

- **Servidor:** Java (manejo concurrente mediante hilos, un hilo por cliente).
- **Cliente:** JavaScript (Node.js, aplicación de consola).

La comunicación entre cliente y servidor se realiza mediante **NDJSON** (*Newline Delimited JSON*), es decir, **un objeto JSON por línea**, separado por el carácter `\n`.

---

## Tecnologías necesarias

### Requisitos de software

Antes de ejecutar el proyecto, es necesario contar con:

- **Java JDK 17** o superior  
- **Maven 3.8** o superior  
- **Node.js 18** o superior  
- Terminal de comandos (Windows / Linux / macOS)  
- (Opcional) **Visual Studio Code** como IDE  

### Red

- Puerto TCP por defecto: **5000**
- El puerto debe estar libre y permitido por el firewall (si se usa red local)

---

## Estructura del proyecto

```text
tcp-chat/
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
```

Ejecución del proyecto
1) Levantar el servidor (Java)

Abrir una terminal y posicionarse en el directorio del servidor:
```
cd server-java
```
Compilar el proyecto:
```
mvn clean package
```
Ejecutar el servidor indicando el puerto (5000 por defecto):
```
mvn exec:java -Dexec.mainClass="com.example.chat.ChatServer" -Dexec.args="5000"
```
Salida esperada: [SERVER] Escuchando en puerto 5000

2) Levantar el cliente (Node.js)
Abrir otra terminal (una por cada cliente que se desee conectar) y ejecutar:
```
cd client-node
npm run start -- 127.0.0.1 5000
```
Salida esperada: [CLIENT] Conectado a 127.0.0.1:5000

Para simular múltiples usuarios, abrir varias terminales y ejecutar el cliente en cada una.

Uso del chat
Envío de mensajes
 - Escribir cualquier texto y presionar Enter.
 - El mensaje será enviado al servidor y difundido a todos los clientes conectados.

Protocolo de comunicación
-Transporte: TCP
-Formato: NDJSON (JSON por línea)
-Cada mensaje termina con \n

Tipos de mensaje soportados:
-chat → mensaje normal de usuario
-cmd → comando enviado por el cliente
-system → mensaje informativo del servidor
-error → mensaje de error

Ejemplos:
```
{"type":"chat","text":"Hola a todos"}
{"type":"cmd","text":"/who"}
```
