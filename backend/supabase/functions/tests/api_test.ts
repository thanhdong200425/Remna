import { assertEquals } from "@std/assert";

import { app } from "../api/app.ts";

Deno.test("GET /api/health returns the service status", async () => {
  const response = await app.request("http://localhost/api/health");

  assertEquals(response.status, 200);
  assertEquals(response.headers.get("content-type"), "application/json");
  assertEquals(await response.json(), { status: "ok", service: "remna-api" });
});

Deno.test("unknown routes return JSON 404", async () => {
  const response = await app.request("http://localhost/api/missing");

  assertEquals(response.status, 404);
  assertEquals(response.headers.get("content-type"), "application/json");
  assertEquals(await response.json(), {
    error: { code: "NOT_FOUND", message: "Route not found" },
  });
});
