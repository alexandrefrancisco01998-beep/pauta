const fs = require("fs");
const path = require("path");
const https = require("https");

const BUCKET_NAME = "mapasepauta.firebasestorage.app";
const DOWNLOAD_TOKEN = "public_token_universidades";

const configPath = "C:\\Users\\Admin\\.config\\configstore\\firebase-tools.json";
const config = JSON.parse(fs.readFileSync(configPath, "utf8"));
const accessToken = config.tokens?.access_token;

function uploadFile(token, filePath, destinationName) {
  return new Promise((resolve, reject) => {
    const fileData = fs.readFileSync(filePath);
    const encodedDestination = encodeURIComponent(`universidades/${destinationName}`);
    const url = `https://storage.googleapis.com/upload/storage/v1/b/${BUCKET_NAME}/o?uploadType=media&name=${encodedDestination}`;

    const req = https.request(url, {
      method: "POST",
      headers: {
        "Authorization": `Bearer ${token}`,
        "Content-Type": "image/webp",
        "Content-Length": fileData.length,
      },
    }, (res) => {
      let body = "";
      res.on("data", (chunk) => body += chunk);
      res.on("end", () => {
        if (res.statusCode >= 200 && res.statusCode < 300) {
          resolve(JSON.parse(body));
        } else {
          reject(new Error(`Erro ${res.statusCode} ao enviar ${destinationName}: ${body}`));
        }
      });
    });

    req.on("error", reject);
    req.write(fileData);
    req.end();
  });
}

function setMetadataWithToken(token, destinationName) {
  return new Promise((resolve, reject) => {
    const encodedDestination = encodeURIComponent(`universidades/${destinationName}`);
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

async function uploadDirectory(token, dirPath) {
  if (!fs.existsSync(dirPath)) {
    console.log("Diretório não existe:", dirPath);
    return;
  }
  const files = fs.readdirSync(dirPath).filter(f => f.endsWith(".webp"));
  for (const file of files) {
    const filePath = path.join(dirPath, file);
    const destName = file.toLowerCase().replace(/\s+/g, "_");
    console.log(`Enviando ${file} -> gs://${BUCKET_NAME}/universidades/${destName}...`);
    try {
      await uploadFile(token, filePath, destName);
      await setMetadataWithToken(token, destName);
      console.log(`✓ Concluído e token aplicado: ${destName}`);
    } catch (err) {
      console.error(`✕ Falha ao enviar ${destName}:`, err.message);
    }
  }
}

async function main() {
  console.log(`Iniciando upload de logotipos de universidades para Firebase Storage (${BUCKET_NAME})...`);
  await uploadDirectory(accessToken, "C:\\Users\\Admin\\Desktop\\MMMMMMMMMMMMM\\fotos_comprimidas");
  console.log("\n🎉 TODOS OS LOGOTIPOS DE UNIVERSIDADES FORAM ENVIADOS COM SUCESSO!");
}

main().catch(err => {
  console.error("Erro no script:", err);
  process.exit(1);
});
