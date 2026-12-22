# RAMOBO Windows

Tauri 2 desktop shell wrapping the shared React web application.

```bash
pnpm --dir .. install
pnpm dev      # requires Tauri system libraries
pnpm build    # creates the Windows installer on a Windows host / CI
```

Background updates use the Tauri updater plugin and signed release artifacts
published from the web homepage download center.
