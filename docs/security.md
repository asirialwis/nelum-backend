# Security

## Encryption

| Where | How |
|---|---|
| Between services | TLS 1.3 with certificates on both sides (`mtls` profile) |
| Password, browser to identity-service | JWE, ECDH-ES on P-256 with AES-256-GCM. The web tier and gateway cannot read it |
| Personal data in Oracle | AES-256-GCM envelope encryption per value |
| Looking up encrypted values | HMAC-SHA-256 blind index with its own key |
| Passwords | Argon2id, 19 MiB, 2 iterations |
| Access tokens | ES256 signature, 5 minutes |
| Refresh tokens | Random 256 bits, stored as SHA-256, new one on every use |
| Browser session | Tokens inside an AES-256-GCM encrypted, HttpOnly, SameSite=Strict cookie |

### Field encryption

Each value is encrypted with its own random key (DEK). The DEK is encrypted with a key-encryption key (KEK) and stored
beside it: `v1.<key id>.<wrapped DEK>.<ciphertext>`. The column name is authenticated, so a value copied to another
column does not decrypt. A value copied to the same column of another row still does.

To rotate a KEK, add the new key and make it active. Old rows stay readable while the old key is configured:

```yaml
nelum.crypto:
  active-key-id: k2
  keys: { k1: ${OLD_KEY}, k2: ${NEW_KEY} }
```

In production, implement `KeyWrapper` with an HSM, a cloud KMS or Vault, so the KEK never enters the application.

## Access

- Two factors to sign in. A new one-time code is needed for every payment and every new payee.
- Codes work once. Five failures, at sign-in or payment, lock the user for 15 minutes.
- Sign-in errors are the same for a wrong password, an unknown user and a locked user.
- A refresh token used again after 10 seconds counts as stolen and ends the session.
- Every service checks the token itself. `/internal/**` needs a service token with the right scope, and the gateway has
  no route to it.
- Customer ids come from the token only. Someone else's account is reported as "not found".
- Sign-in events go to `auth_audit_events`.
- Logs never contain request bodies, query strings, tokens or account numbers. Customers appear by internal id only.

## Not ready for production

- Keys and passwords come from environment variables. Use a secret manager.
- Kafka, Redis and Oracle connections are not encrypted. Use SASL_SSL, TLS and TCPS.
- Oracle files are not encrypted. Use Transparent Data Encryption with an edition that includes it.
- The web app is served over HTTP on localhost. Put a TLS proxy or ingress in front. Prefer one that supports
  the X25519MLKEM768 key exchange, against recorded traffic being decrypted by future quantum computers.
- Services own their tables, so an attacker inside account-service could drop the append-only trigger. Use separate
  database users for migrations and for running.
- The log collector can control Docker through its socket, and Loki has no login. Both are for development only.
- One JWT signing key. Rotation without sign-outs needs two published keys during the change.
- A signed-out access token stays valid for up to 5 minutes.
- No fraud detection, no device binding, and one-time codes can still be phished. Passkeys solve the last one.
- No independent penetration test.
