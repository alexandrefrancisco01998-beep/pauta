const fs = require("fs");
const path = require("path");
const https = require("https");

const BUCKET_NAME = "mapasepauta.firebasestorage.app";
const configPath = "C:\\Users\\Admin\\.config\\configstore\\firebase-tools.json";
const config = JSON.parse(fs.readFileSync(configPath, "utf8"));
const accessToken = config.tokens?.access_token;
const DOWNLOAD_TOKEN = "public_token_ifp_logos";

function setMetadataWithToken(token, destinationName) {
  return new Promise((resolve, reject) => {
    const encodedDestination = encodeURIComponent(`ifp_logos/${destinationName}`);
    const url = `https://storage.googleapis.com/storage/v1/b/${BUCKET_NAME}/o/${encodedDestination}`;

    const postData = JSON.stringify({
      metadata: {
        firebaseStorageDownloadTokens: DOWNLOAD_TOKEN,
      },
    });

    const req = https.request(url, {
      method: "PATCH",
      headers: {
        "Authorization": `Bearer ${token}`,
        "Content-Type": "application/json",
        "Content-Length": Buffer.byteLength(postData),
      },
    }, (res) => {
      let body = "";
      res.on("data", (chunk) => body += chunk);
      res.on("end", () => {
        if (res.statusCode >= 200 && res.statusCode < 300) {
          resolve(JSON.parse(body));
        } else {
          reject(new Error(`Erro ${res.statusCode}: ${body}`));
        }
      });
    });

    req.on("error", reject);
    req.write(postData);
    req.end();
  });
}

async function processDir(token, dirPath) {
  if (!fs.existsSync(dirPath)) return;
  const files = fs.readdirSync(dirPath).filter(f => f.endsWith(".webp"));
  for (const file of files) {
    const destName = file.toLowerCase();
    console.log(`Configurando token em ${destName}...`);
    try {
      await setMetadataWithToken(token, destName);
      console.log(`✓ ${destName}: Token public_token_ifp_logos aplicado!`);
    } catch (e) {
      console.error(`✕ ${destName}: Erro -`, e.message);
    }
  }
}

async function main() {
  console.log("Iniciando configuração de download tokens públicos para todos os logotipos...");
  await processDir(accessToken, "C:\\Users\\Admin\\Desktop\\MMMMMMMMMMMMM\\EPF");
  await processDir(accessToken, "C:\\Users\\Admin\\Desktop\\MMMMMMMMMMMMM\\IFPS");
  console.log("\n🎉 TODOS OS LOGOTIPOS AGORA POSSUEM TOKEN DE DOWNLOAD PÚBLICO!");
}

main().catch(err => {
  console.error("Erro:", err);
});
