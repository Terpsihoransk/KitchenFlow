import { onRequest } from "firebase-functions/v2/https";

/**
 * Sprint 0 health check. Приглашения и членство появятся в KF-093/KF-094.
 */
export const health = onRequest((_request, response) => {
  response.json({ ok: true, service: "kitchenflow-functions", version: "0.1.0" });
});
