# Deployment comparison: local vs cloud VM vs managed containers

Brief Phase 2, item 7: our local deployment compared with two cloud options in cost, scaling and risk.
The stack being deployed is the same in all three: PayLink app, SQL Server, RabbitMQ (and, for tests and the demo,
the three mock billers).

> Prices are rough monthly estimates for a small setup (one region, 2 vCPU / 8 GB for the app) and change often.
> Check the provider's price calculator before using them in a decision.

## Options

| | A. Local (what we run) | B. Cloud virtual machine | C. Managed containers + managed services |
|---|---|---|---|
| **What it is** | `docker compose` on a team laptop that is also the GitHub self-hosted runner (`scripts/deploy-local.ps1`) | One Linux VM (for example Azure B2ms / AWS t3.large) running the same `docker-compose.yml` | App image on a managed container service (Azure Container Apps / AWS ECS Fargate); managed SQL database; managed RabbitMQ (for example Amazon MQ / CloudAMQP) |
| **Change to our code** | none | none (copy compose + `.env`) | config only: connection strings to the managed services; images pushed to a registry |
| **Cost** | ≈ 0 (hardware we own, electricity) | ≈ $60–90 / month for the VM + disk; SQL Server must be **Express** (free, 10 GB limit) or licensed – Developer edition is not allowed in production | ≈ $150–400 / month: containers $30–80, managed SQL $15–250 (by tier), managed RabbitMQ $20–60, registry + logs |
| **Scaling** | none: one laptop, one instance | vertical only (bigger VM, restart needed); horizontal needs a load balancer and more VMs, set up by hand | horizontal autoscaling of the app by CPU / requests; database and broker scale by tier; scale to more instances in minutes |
| **Availability** | laptop off = system off; no backups by default | one VM = single point of failure; we patch the OS, Docker, SQL Server; backups by hand or VM snapshots | provider runs the platform; multi-instance app; managed DB with automated backups and failover options |
| **Security** | only on the team network; dev passwords | public IP: we must configure firewall, TLS, secrets, OS updates | managed TLS, secret store, private networking; smaller surface we operate |
| **Deployment** | push to `main` → self-hosted runner → compose → health check → automatic rollback | runner on the VM (or SSH from GitHub Actions) → compose; same scripts | GitHub Actions builds and pushes the image, then a new **revision** is rolled out; rollback = switch traffic to the previous revision |
| **Risk** | lowest money risk, highest availability risk; fine for a course, a demo and the TA | medium: the team becomes the operations team; one VM failure stops everything | lowest operational risk; risk of cost surprises (autoscaling, egress, logs) and of provider lock-in |

## Recommendation

| Situation | Choice | Why |
|---|---|---|
| This course: demo, TA grading, discussion | **A. Local** | Free, the whole stack in one command, CI deploys it on every push to `main` with a health check and rollback |
| A first pilot with a few real users | **B. Cloud VM** | Same compose file and scripts, small fixed cost; add TLS, backups and monitoring |
| PayLink as described in the brief (millions of users, "busiest day of the month") | **C. Managed containers** | Autoscaling for peak days, managed database backups and failover for money data, rolling deploys and instant rollback; the stateless app (all state in SQL Server and RabbitMQ) fits this model with no code change |

Our architecture keeps the move from A to C cheap: one container image per component, configuration from
environment variables (`DB_HOST`, `RABBITMQ_HOST`, biller URLs), health endpoints for the platform's probes, and
modules that can later be split (Notifications and Reconciliation already communicate only through RabbitMQ).
