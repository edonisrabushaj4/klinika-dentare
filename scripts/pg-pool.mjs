/**
 * Pool options for node-postgres.
 *
 * pg-connection-string treats sslmode=require as verify-full, and the parsed
 * connection string OVERRIDES an explicit Pool `ssl` option. Supabase's pooler
 * chain is not in Node's trust store (SELF_SIGNED_CERT_IN_CHAIN), so remote
 * hosts connect with TLS but without certificate verification.
 */
/**
 * @param {string} connectionString
 * @param {number} [max]
 * @returns {{ connectionString: string, max: number, ssl?: { rejectUnauthorized: boolean } }}
 */
export function pgPoolConfig(connectionString, max = 1) {
  const cleaned = String(connectionString)
    .replace(/([?&])sslmode=[^&]*/gi, "$1")
    .replace(/([?&])ssl=[^&]*/gi, "$1")
    .replace(/\?&+/g, "?")
    .replace(/&&+/g, "&")
    .replace(/[?&]$/, "");
  let host = "";
  try {
    host = new URL(cleaned).hostname;
  } catch {
    host = "";
  }
  const local = host === "localhost" || host === "127.0.0.1" || host === "::1";
  return local
    ? { connectionString: cleaned, max }
    : { connectionString: cleaned, max, ssl: { rejectUnauthorized: false } };
}
