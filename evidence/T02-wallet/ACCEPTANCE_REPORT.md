# T02 Wallet recharge foundation

## Scope

Implemented the wallet recharge page, MySQL wallet schema, recharge order API, idempotent ledger, and isolated Docker development profile. This evidence does not claim formal WeChat Pay v3 completion.

## Executed checks

| Check | Result | Evidence |
|---|---|---|
| Docker MySQL 8.4 and backend health | PASS | `scripts/start-dev.sh`; backend `healthy`; `/actuator/health` returned `{"status":"UP"}` |
| Flyway wallet migration | PASS | `flyway_schema_history` contains version `4`, `wallets` and recharge tables exist |
| Wallet packages/balance/orders | PASS | HTTP 200 from `/api/v1/wallet/packages`, `/api/v1/wallet`, `/api/v1/wallet/orders` |
| Test recharge | PASS | 20 coins / 2000 fen transitioned to `PAID` and ledger balance increased |
| Order idempotency | PASS | Repeating the same `idempotencyKey` returned the same order and did not create another transaction |
| Payment notification idempotency | PASS | Repeating `notificationId=notif-codex-3` did not increase balance twice |
| Real WeChat Pay v3 | BLOCKED_EXTERNAL | Merchant ID, certificate/private key, API v3 key and notify URL are not configured |
| WeChat DevTools visual acceptance | NOT_RUN | User will tune/accept the page later |
| Wallet WXML compile | PASS | Removed unsupported template `.toFixed()` calls; JSON and diff checks passed |
| Detail API and customer service config | PASS | `GET /api/v1/posts/12341` and `GET /api/v1/config/public` returned real MySQL-backed data |

## Development endpoint

`http://127.0.0.1:18085/api/v1`

The service remains running after the verification. Run `bash scripts/start-dev.sh` to restart it.
