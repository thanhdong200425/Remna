import { Hono } from "hono";

import { healthRoutes } from "./routes/health.ts";

export const app = new Hono().basePath("/api");

app.route("/", healthRoutes);

app.notFound((context) =>
  context.json(
    {
      error: {
        code: "NOT_FOUND",
        message: "Route not found",
      },
    },
    404,
  )
);
