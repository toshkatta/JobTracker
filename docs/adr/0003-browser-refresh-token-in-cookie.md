# Browsers get the Refresh Token in a cookie

Mobile clients get the **Refresh Token** in the response body and keep it in the platform's secure storage. A browser app has nowhere to keep it that JavaScript can't read, so the `/api/auth/web/*` endpoints set it in an `HttpOnly; Secure; SameSite=Strict` cookie scoped to `Path=/api/auth/web`, and return only the 15-minute access token in the body, which the app keeps in memory. Both variants issue tokens through the same `AuthService`; only the transport differs.

Browser clients call the API same-origin, through a reverse proxy or a dev-server proxy, so there is no CORS configuration, and that is what makes `SameSite=Strict` workable. CSRF protection stays disabled: the cookie is only sent same-site and only to `/api/auth/web/*`, where a forged request could at most refresh (and can't read the response) or log the **User** out.

## Considered Options

- **The body for every client**: one set of endpoints, but any injected script could read a 7-day credential.
- **A cross-origin browser client**: would need CORS rules and a cookie sent cross-site, which `SameSite=Strict` forbids and which brings back the need for CSRF protection.
