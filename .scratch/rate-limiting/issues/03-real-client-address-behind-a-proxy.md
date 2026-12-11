# 03: Count the real client behind a reverse proxy

**What to build:** Behind a reverse proxy, every request reaches the app from the proxy's address, so all browser users would share one count. Set `server.forward-headers-strategy=native` so Tomcat takes the client's address from the proxy's `X-Forwarded-For`. The probe that settles the behaviour is under "Client address behind a proxy" in `../spec.md`.

**Blocked by:** 01 (Rate-limit login per client address)

**Status:** ready-for-agent

- [ ] `server.forward-headers-strategy=native` in `application.properties`, with a comment saying why
- [ ] `OpenApiDocsTest` and the rest of the suite still pass. The setting also makes Tomcat honour `X-Forwarded-Proto` and `X-Forwarded-Host`, which change absolute URLs the app builds
- [ ] README: a sentence in the rate-limiting "Design decisions" bullet saying the client address comes from `X-Forwarded-For` only when the request comes from a private-network proxy, and that a proxy on a public address needs `server.tomcat.remoteip.internal-proxies`
- [ ] Tests, on a real server (`RANDOM_PORT` and `HttpClient`, as in `UnexpectedErrorApiTest`, since MockMvc never reads `X-Forwarded-For`), with 3 logins per `PT1H`:
  - logins carrying `X-Forwarded-For` with two different client addresses are counted separately: one is refused at its 4th login while the other is still served
  - an address the client prepends (`X-Forwarded-For: 198.51.100.1, <real>` vs `198.51.100.2, <real>`) doesn't get a fresh count: the 4th such login is refused
