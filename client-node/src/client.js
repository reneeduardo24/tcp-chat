import net from "net";
import readline from "readline";

const host = process.argv[2] ?? "127.0.0.1";
const port = Number(process.argv[3] ?? "5000");

const socket = net.createConnection({ host, port });

const rl = readline.createInterface({
  input: process.stdin,
  output: process.stdout,
  prompt: "> "
});

socket.setEncoding("utf8");

let buffer = "";

socket.on("connect", () => {
  console.log(`[CLIENT] Conectado a ${host}:${port}`);
  rl.prompt();
});

socket.on("data", (chunk) => {
  buffer += chunk;

  // NDJSON: procesar por líneas
  while (true) {
    const idx = buffer.indexOf("\n");
    if (idx < 0) break;

    const line = buffer.slice(0, idx).trim();
    buffer = buffer.slice(idx + 1);

    if (!line) continue;

    try {
      const msg = JSON.parse(line);
      const tag = msg.type?.toUpperCase() ?? "MSG";
      const from = msg.from ?? "server";
      const text = msg.text ?? "";
      console.log(`\n[${tag}] ${from}: ${text}`);
    } catch {
      console.log(`\n[RAW] ${line}`);
    }

    rl.prompt();
  }
});

socket.on("close", () => {
  console.log("\n[CLIENT] Conexión cerrada.");
  process.exit(0);
});

socket.on("error", (err) => {
  console.error("[CLIENT] Error:", err.message);
  process.exit(1);
});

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
