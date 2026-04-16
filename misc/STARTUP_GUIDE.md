# Docker + PostgreSQL Startup Guide

## Complete Startup Sequence

### Step 1: Clean Previous Containers (if needed)

```bash
docker-compose down -v
```

This removes old containers and volumes completely.

### Step 2: Start Docker Compose

```bash
docker-compose up -d
```

### Step 3: Wait for PostgreSQL to Initialize

PostgreSQL needs **2-3 minutes** to:

1. Start the database server
2. Create the `trader` user
3. Create the `trading_system` database
4. Execute `init.sql` script

**DO NOT** try to connect or deploy services during this time!

### Step 4: Run Verification

```bash
check-postgres.bat
```

This checks:

- Docker is running
- PostgreSQL is accepting connections
- Database `trading_system` exists
- Tables were created by init.sql

### Step 5: Deploy/Start Services

Once verification passes, you can:

- Run Spring Boot application
- Deploy to Docker container
- Deploy to Kubernetes

---

## What the Files Do

### docker-compose.yml

- **postgres service**: Runs PostgreSQL 15
- **postgres_data volume**: Stores database permanently
- **Environment variables**: Sets credentials for `trader` user
- **init.sql**: Creates tables automatically on first run

### check-postgres.bat

- **pg_isready**: Checks if PostgreSQL is accepting connections
- **Auto-retry**: Waits 30 seconds and tries again if not ready
- **Database check**: Verifies `trading_system` database exists
- **Tables check**: Lists created tables

---

## Troubleshooting

### PostgreSQL Container Stopped

**Symptom:** `docker exec postgres pg_isready` says container not found

**Fix:**

```bash
docker ps -a
docker-compose logs
docker-compose up -d
```

### "Init.sql not executed" / No tables exist

**Symptom:** `\dt` shows no tables

**Fix:**

```bash
docker-compose down -v
docker-compose up -d
# Wait full 3 minutes
check-postgres.bat
```

### Port 5432 already in use

**Symptom:** `docker-compose up` fails with "port already in use"

**Fix:**

```bash
docker-compose down
# OR change docker-compose.yml port from 5432:5432 to 5433:5432
```

### Permission Denied on init.sql

**Symptom:** PostgreSQL logs show permission errors

**Fix:**

```bash
docker-compose down
docker system prune -a
docker-compose up -d
```

---

## Verification Checklist

- [ ] Docker is running (`docker ps` shows containers)
- [ ] PostgreSQL container is UP (`docker ps | grep postgres`)
- [ ] PostgreSQL is accepting connections (`check-postgres.bat` passes)
- [ ] Database `trading_system` exists
- [ ] Tables exist: `SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public';`
- [ ] Can connect: `docker exec postgres psql -U trader -d trading_system`

---

## Quick Commands

```bash
# View logs
docker-compose logs postgres

# Enter PostgreSQL shell
docker exec -it postgres psql -U root -d trading_system

# Check database size
docker exec postgres psql -U root -d trading_system -c "\db+"

# Restart PostgreSQL (keep data)
docker-compose restart postgres

# Full reset (delete all data)
docker-compose down -v && docker-compose up -d
```
