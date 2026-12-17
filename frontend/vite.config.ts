import react from "@vitejs/plugin-react";
import { defineConfig } from "vitest/config"; // aceita também a chave "test"

// Em desenvolvimento, o frontend e a API ficam na mesma origem (D31).
// /api é encaminhado ao backend, então o cookie do refresh token funciona sem CORS.
// Assim o cookie HttpOnly (Path=/api/auth) é enviado e recebido normalmente.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      "/api": {
        target: "http://localhost:8080",
        changeOrigin: false,
      },
    },
  },
  test: {
    environment: "jsdom",
    globals: true,
  },
});
