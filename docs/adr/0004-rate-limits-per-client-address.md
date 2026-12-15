# Login and registration are rate-limited per client address

Login and web login share one count per client address, and registration has its own; every request counts, successful or not. An IPv6 address counts by its `/64`, which one machine usually holds whole and could otherwise rotate through for a fresh count. Behind a reverse proxy the address comes from `X-Forwarded-For`, trusted only from a proxy on a private-network or loopback address, so a client connecting directly from a public address can't forge it; a proxy on a public address must be listed in `server.tomcat.remoteip.internal-proxies`, or every client shares the proxy's count. The counts live in memory, so they reset on restart and each instance counts separately.

## Considered Options

- **Per account**: would let anyone lock a **User** out by failing logins with their email. Per address, an attacker only locks out themselves.
- **Counting only failures**: a correct password would then still answer differently from a wrong one once the count is used up, telling an attacker their guess was right.
- **A shared store such as PostgreSQL**: correct across instances, but the app runs as one instance, so it would add a query to every login for no gain. Revisit if the app ever runs as several.
- **Limiting refresh and logout too**: a **Refresh Token** is 256 random bits, so guessing one is hopeless, and browsers refresh from every tab.
