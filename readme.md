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
   Ensure `POSTGRES_PASSWORD` is set and `JWT_SECRET` is at least 32 characters.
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

## Backups & Restore (PostgreSQL + Uploads + DigitalOcean Spaces SGP1)

Automated scripts are provided in `scripts/backup.sh` (retains 14 daily local backups and uploads a private copy to DigitalOcean Spaces `SGP1` when `DO_SPACES_BUCKET` is set) and `scripts/restore.sh`:
```bash
chmod +x scripts/backup.sh scripts/restore.sh
./scripts/backup.sh
# Restore from a local snapshot:
./scripts/restore.sh ./backups/20261223T050000Z
# Or restore directly from DigitalOcean Spaces (SGP1):
./scripts/restore.sh --from-spaces 20261223T050000Z
```

To enable off-server backups:
1. Create a **private** Space in **Singapore (`sgp1`)** in DigitalOcean (with **File Listing** disabled / restricted) and optionally add a 30-day lifecycle expiration rule.
2. Generate a Spaces access key & secret key scoped to that Space, and set `DO_SPACES_BUCKET`, `DO_SPACES_ACCESS_KEY`, and `DO_SPACES_SECRET_KEY` in `.env` (never commit `.env`).

## Production Deployment (DigitalOcean Ubuntu VM — Bangalore / BLR1)

1. **Create Droplet**:
   - Region: **Bangalore (BLR1)**
   - OS: **Ubuntu 24.04 LTS**
   - Install Docker & Docker Compose plugin (`apt install -y docker.io docker-compose-v2`) and Caddy (`apt install -y caddy`).
2. **Configure Firewall (UFW)**:
   ```bash
   ufw allow OpenSSH
   ufw allow 80/tcp
   ufw allow 443/tcp
   ufw enable
   ```
   The `frontend` container binds to `127.0.0.1:8081` only, so external traffic can only enter through Caddy over HTTPS/HTTP.
3. **DNS**:
   - Point your domain's `A` record (e.g., `menu.yourdomain.com`) to the Droplet's public IPv4 address.
4. **Configure `.env` & Start Stack**:
   ```bash
   cp .env.example .env
   # Set POSTGRES_PASSWORD, JWT_SECRET (32+ chars), INVITE_CODE, APP_BASE_URL=https://menu.yourdomain.com,
   # CORS_ALLOWED_ORIGINS=https://menu.yourdomain.com, FRONTEND_PORT=8081
   docker compose up --build -d
   ```
5. **Configure Caddy (`/etc/caddy/Caddyfile`)**:
   ```caddyfile
   menu.yourdomain.com {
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
