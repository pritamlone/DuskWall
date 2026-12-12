# DuskWall Unsplash Edge Proxy

Deploys a lightweight Cloudflare Worker that injects your Unsplash `Client-ID` header server-side so zero API keys are ever shipped inside the Android release APK.

## 2-Minute Deploy

1. Install Wrangler:
   ```bash
   npm install -g wrangler
   wrangler login
   ```
2. Set your Unsplash **Access Key** (never your Secret Key) as an encrypted Cloudflare Worker secret:
   ```bash
   cd unsplash-proxy
   wrangler secret put UNSPLASH_ACCESS_KEY
   ```
3. Deploy:
   ```bash
   wrangler deploy
   ```
4. Add the deployed worker URL to your gitignored `local.properties`:
   ```properties
   UNSPLASH_PROXY_BASE_URL=https://duskwall-unsplash-proxy.<your-subdomain>.workers.dev/
   ```
