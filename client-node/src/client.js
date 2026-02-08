/**
 * Cliente TCP (Node.js) para el sistema de chat.
 *
 * Características:
 * - Se conecta a un servidor TCP (host/puerto por argumentos o valores por defecto).
 * - Lee entradas del usuario desde consola (stdin) usando readline.
 * - Envía mensajes al servidor en formato NDJSON (JSON por línea).
 * - Recibe datos del servidor y los procesa como NDJSON para reconstruir mensajes completos.
 * - Soporta comandos (líneas que empiezan con "/") enviándolos como {type:"cmd"}.
 *
 * Ejecución:
 *   node src/client.js [host] [port]
 * Ejemplo:
 *   node src/client.js 127.0.0.1 5000
 */

import net from "net";
import readline from "readline";

/**
 * Host del servidor.
 * Se toma del argumento 2 (posición 2 en argv) o se usa localhost por defecto.
 */
const host = process.argv[2] ?? "127.0.0.1";

/**
 * Puerto del servidor.
 * Se toma del argumento 3 (posición 3 en argv) o se usa 5000 por defecto.
 */
const port = Number(process.argv[3] ?? "5000");

/**
 * Socket TCP conectado al servidor.
 * net.createConnection abre la conexión y dispara el evento "connect" al establecerla.
 */
const socket = net.createConnection({ host, port });

/**
 * Interfaz de consola para leer entradas del usuario (una línea por vez).
 */
const rl = readline.createInterface({
  input: process.stdin,
  output: process.stdout,
  prompt: "> "
});

/**
 * Se define el encoding para que los datos recibidos se interpreten como texto.
 */
socket.setEncoding("utf8");

/**
 * Buffer de acumulación para reconstruir mensajes NDJSON.
 * TCP es un flujo: un "data" puede traer medio mensaje o varios mensajes juntos.
 */
let buffer = "";

/**
 * Evento: conexión establecida.
 * Se notifica y se muestra el prompt para comenzar a escribir.
 */
socket.on("connect", () => {
  console.log(`[CLIENT] Conectado a ${host}:${port}`);
  rl.prompt();
});

/**
 * Evento: recepción de datos desde el servidor.
 * Se implementa un parser de NDJSON:
 * - Se acumula en buffer.
 * - Se separa por saltos de línea.
 * - Cada línea se intenta parsear como JSON.
 */
socket.on("data", (chunk) => {
  buffer += chunk;

  // NDJSON: procesar por líneas completas (terminadas en "\n")
  while (true) {
    const idx = buffer.indexOf("\n");
    if (idx < 0) break;

    const line = buffer.slice(0, idx).trim();
    buffer = buffer.slice(idx + 1);

    if (!line) continue;

    try {
      // Mensaje esperado: JSON con campos {type, from, text, ...}
      const msg = JSON.parse(line);
      const tag = msg.type?.toUpperCase() ?? "MSG";
      const from = msg.from ?? "server";
      const text = msg.text ?? "";

      console.log(`\n[${tag}] ${from}: ${text}`);
    } catch {
      // Si el servidor enviara texto no-JSON (o llega corrupto), se imprime en bruto.
      console.log(`\n[RAW] ${line}`);
    }

    // Re-muestra prompt tras imprimir mensajes recibidos
    rl.prompt();
  }
});

/**
 * Evento: conexión cerrada (por el servidor o por el cliente).
 * Se termina el proceso.
 */
socket.on("close", () => {
  console.log("\n[CLIENT] Conexión cerrada.");
  process.exit(0);
});

/**
 * Evento: error en el socket (por ejemplo, servidor no disponible).
 * Se imprime el error y se termina el proceso con código 1.
 */
socket.on("error", (err) => {
  console.error("[CLIENT] Error:", err.message);
  process.exit(1);
});

/**
 * Evento: el usuario escribe una línea en la consola.
 * - Si la línea empieza con "/", se envía como comando: {type:"cmd", text:"/..." }
 * - En caso contrario, se envía como chat: {type:"chat", text:"..." }
 *
 * Nota: siempre se envía como NDJSON, es decir, JSON + "\n".
 */
rl.on("line", (input) => {
  const text = input.trim();
  if (!text) {
    rl.prompt();
    return;
  }

  // Mandamos siempre JSON (type chat o cmd)
  const payload = text.startsWith("/")
    ? { type: "cmd", text }
    : { type: "chat", text };

  socket.write(JSON.stringify(payload) + "\n");
  rl.prompt();
});
