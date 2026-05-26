#!/usr/bin/env node

const fs = require("fs");
const https = require("https");
const os = require("os");
const path = require("path");
const { spawn, spawnSync } = require("child_process");

const packageJson = require("../package.json");

const APP_NAME = "java-essearch-mcp";
const MIN_JAVA_MAJOR = 17;
const REPOSITORY = process.env.ES_MCP_REPOSITORY || "passerby1995/java-essearch-mcp";
const VERSION = process.env.ES_MCP_VERSION || packageJson.version;
const RELEASE_TAG = process.env.ES_MCP_RELEASE_TAG || `v${VERSION}`;
const DEFAULT_JAR_URL =
  `https://github.com/${REPOSITORY}/releases/download/${RELEASE_TAG}/${APP_NAME}-${VERSION}.jar`;
const JAR_URL = process.env.ES_MCP_JAR_URL || DEFAULT_JAR_URL;

main().catch((error) => {
  console.error(`[${APP_NAME}] ${error.message}`);
  process.exit(1);
});

async function main() {
  ensureJava17();

  const jarPath = await ensureJar();
  const childEnv = { ...process.env };
  if (!childEnv.ES_URL && childEnv.ES_HOST) {
    childEnv.ES_URL = childEnv.ES_HOST;
  }

  const child = spawn("java", ["-jar", jarPath], {
    stdio: "inherit",
    env: childEnv
  });

  child.on("exit", (code, signal) => {
    if (signal) {
      process.kill(process.pid, signal);
      return;
    }
    process.exit(code || 0);
  });

  child.on("error", (error) => {
    console.error(`[${APP_NAME}] failed to start java: ${error.message}`);
    process.exit(1);
  });
}

function ensureJava17() {
  const result = spawnSync("java", ["-version"], {
    encoding: "utf8"
  });

  if (result.error) {
    throw new Error("Java was not found. Please install Java 17 or newer and make sure `java` is on PATH.");
  }

  const versionOutput = `${result.stderr || ""}\n${result.stdout || ""}`;
  const major = parseJavaMajorVersion(versionOutput);
  if (!major || major < MIN_JAVA_MAJOR) {
    throw new Error(`Java 17 or newer is required. Detected version output: ${versionOutput.trim() || "unknown"}`);
  }
}

function parseJavaMajorVersion(output) {
  const match = output.match(/version "(?<version>[^"]+)"/);
  if (!match || !match.groups.version) {
    return null;
  }

  const version = match.groups.version;
  if (version.startsWith("1.")) {
    return Number(version.split(".")[1]);
  }
  return Number(version.split(".")[0]);
}

async function ensureJar() {
  const cacheDir = getCacheDir();
  const jarPath = path.join(cacheDir, "server.jar");
  if (fs.existsSync(jarPath) && fs.statSync(jarPath).size > 0) {
    return jarPath;
  }

  fs.mkdirSync(cacheDir, { recursive: true });
  const tmpPath = `${jarPath}.download`;
  await downloadFile(JAR_URL, tmpPath);
  fs.renameSync(tmpPath, jarPath);
  return jarPath;
}

function getCacheDir() {
  if (process.env.ES_MCP_CACHE_DIR) {
    return path.join(process.env.ES_MCP_CACHE_DIR, VERSION);
  }

  if (process.platform === "win32" && process.env.LOCALAPPDATA) {
    return path.join(process.env.LOCALAPPDATA, APP_NAME, VERSION);
  }

  const xdgCacheHome = process.env.XDG_CACHE_HOME || path.join(os.homedir(), ".cache");
  return path.join(xdgCacheHome, APP_NAME, VERSION);
}

function downloadFile(url, destination) {
  return new Promise((resolve, reject) => {
    const file = fs.createWriteStream(destination);

    const request = https.get(url, {
      headers: {
        "User-Agent": `${APP_NAME}/${VERSION}`
      }
    }, (response) => {
      if ([301, 302, 303, 307, 308].includes(response.statusCode)) {
        file.close();
        fs.rmSync(destination, { force: true });
        downloadFile(response.headers.location, destination).then(resolve, reject);
        return;
      }

      if (response.statusCode !== 200) {
        file.close();
        fs.rmSync(destination, { force: true });
        reject(new Error(`failed to download server jar from ${url}; HTTP ${response.statusCode}`));
        return;
      }

      response.pipe(file);
      file.on("finish", () => {
        file.close(resolve);
      });
    });

    request.on("error", (error) => {
      file.close();
      fs.rmSync(destination, { force: true });
      reject(error);
    });
  });
}
