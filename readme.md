# LiveMenu

Real-time digital QR menu for restaurants. An owner sets up a menu once, downloads one permanent printable QR code (`/m/{slug}`), and toggles item availability in real time with one tap (**Drop for today** / **Undo**).

## Tech Stack
- **Backend**: Java 21, Spring Boot 3.4, Spring Security (BCrypt + JWT), Spring Data JPA, Flyway, ZXing (QR PNG)
- **Database**: PostgreSQL 16
- **Frontend**: React 18, TypeScript, Vite, Tailwind CSS
- **Real-time**: Server-Sent Events (`text/event-stream`) with auto-reconnect and day-reset refresh
- **Deployment**: Docker Compose + Nginx

## Quick Start (Docker Compose)

1. Copy `.env.example` to `.env` and set strong secrets:
   ```bash
   cp .env.example .env
   ```
   Ensure `POSTGRES_PASSWORD`, `INVITE_CODE`, and `JWT_SECRET` (at least 32 characters) are set.
2. Start the stack:
   ```bash
   docker compose up --build -d
   ```
3. Open:
   - Owner Dashboard: `http://127.0.0.1:8081/owner/register` (or your `FRONTEND_PORT`)
   - Customer Menu: `http://127.0.0.1:8081/m/{slug}` (from **Profile & QR**)

## Local Development (Without Docker)

### Backend
Requires Java 21, Maven 3.9+, and a running PostgreSQL instance:
```bash
export DB_URL=jdbc:postgresql://localhost:5432/livemenu
export DB_USER=livemenu
export DB_PASSWORD=your-password
export JWT_SECRET=your-secret-at-least-32-characters-long
export INVITE_CODE=your-invite-code
export APP_BASE_URL=http://localhost:5173
mvn -f backend/pom.xml spring-boot:run
```

### Frontend
Requires Node.js 20+:
```bash
npm --prefix frontend install
npm --prefix frontend run dev
```

## Running Tests

- **Backend unit & integration tests**:
  ```bash
  mvn -f backend/pom.xml test
  ```
- **Frontend typecheck & production build**:
  ```bash
  npm --prefix frontend run build
  ```

## Backups & Restore (PostgreSQL + Uploads + Oracle Object Storage)

Automated scripts are provided in `scripts/backup.sh` (retains 14 daily local backups and uploads a copy to a private S3-compatible bucket such as Oracle Object Storage when `BACKUP_S3_BUCKET` is set) and `scripts/restore.sh`:
```bash
chmod +x scripts/backup.sh scripts/restore.sh
./scripts/backup.sh
# Restore from a local snapshot:
./scripts/restore.sh ./backups/20261223T050000Z
# Or restore directly from Oracle Object Storage:
./scripts/restore.sh --from-s3 20261223T050000Z
```

To enable off-server backups on Oracle Cloud (Always Free 20 GB limit):
1. Create a **Private** Standard Object Storage bucket (e.g., `livemenu-backups`) and add a lifecycle rule to delete objects older than 30 days.
2. Under **User Settings → Customer Secret Keys**, generate a key pair and set `BACKUP_S3_BUCKET`, `BACKUP_S3_REGION`, `BACKUP_S3_ENDPOINT`, `BACKUP_S3_ACCESS_KEY`, and `BACKUP_S3_SECRET_KEY` in `.env` (never commit `.env`).

## Production Deployment (Oracle Cloud Always Free Arm VM + DuckDNS + Caddy)

1. **Create Always Free Arm VM**:
   - Shape: **VM.Standard.A1.Flex** (e.g. 2 OCPUs, 12 GB RAM, ~47 GB boot volume — within Always Free 4 OCPU / 24 GB / 200 GB limits).
   - OS: **Ubuntu 24.04 Minimal aarch64**.
2. **Open Both Firewalls (OCI VCN + Ubuntu iptables)**:
   - In OCI Console → **VCN → Subnet → Default Security List**, add Ingress Rules for `0.0.0.0/0` TCP ports `80` and `443`.
   - On the Ubuntu VM, OCI images ship with a `REJECT` rule in `/etc/iptables/rules.v4` ahead of `ufw`; insert `ACCEPT` rules for ports `80` and `443` before the `REJECT` rule and save with `netfilter-persistent save`.
3. **DuckDNS Subdomain**:
   - Create a free `<name>.duckdns.org` subdomain pointing to the VM's public IPv4 address.
4. **Configure `.env` & Start Stack**:
   ```bash
   cp .env.example .env
   # Set POSTGRES_PASSWORD, JWT_SECRET (32+ chars), INVITE_CODE,
   # APP_BASE_URL=https://<name>.duckdns.org, CORS_ALLOWED_ORIGINS=https://<name>.duckdns.org,
   # FRONTEND_PORT=8081, and BACKUP_S3_* variables
   docker compose up --build -d
   ```
5. **Configure Caddy (`/etc/caddy/Caddyfile`)**:
   ```caddyfile
   <name>.duckdns.org {
       reverse_proxy 127.0.0.1:8081 {
           flush_interval -1
       }
   }
   ```
   Reload Caddy (`systemctl reload caddy`). `flush_interval -1` ensures SSE updates reach customers within 2 seconds.
6. **Schedule Daily Backups (cron)**:
   ```bash
   crontab -e
   # Add daily 03:30 UTC (09:00 IST) backup:
   30 3 * * * cd /opt/livemenu && ./scripts/backup.sh >> /var/log/livemenu-backup.log 2>&1
   ```
