import * as THREE from "three";
import { OrbitControls } from "three/addons/controls/OrbitControls.js";

const form = document.querySelector("#designForm");
const requirement = document.querySelector("#requirement");
const runFea = document.querySelector("#runFea");
const runButton = document.querySelector("#runButton");
const statusText = document.querySelector("#statusText");
const statusDot = document.querySelector("#statusDot");
const downloadLink = document.querySelector("#downloadLink");
const log = document.querySelector("#log");
const stageStrip = document.querySelector("#stageStrip");

const fields = {
  title: document.querySelector("#resultTitle"),
  domain: document.querySelector("#domain"),
  geometryType: document.querySelector("#geometryType"),
  material: document.querySelector("#material"),
  score: document.querySelector("#score"),
  iterations: document.querySelector("#iterations"),
  safetyFactor: document.querySelector("#safetyFactor"),
  paramList: document.querySelector("#paramList"),
};

const viewer = document.querySelector("#viewer");
const scene = new THREE.Scene();
const camera = new THREE.PerspectiveCamera(42, 1, 0.1, 5000);
camera.position.set(250, 180, 260);

const renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true });
renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2));
viewer.appendChild(renderer.domElement);

const controls = new OrbitControls(camera, renderer.domElement);
controls.enableDamping = true;

scene.add(new THREE.HemisphereLight(0xffffff, 0x8ba0b6, 2.1));
const keyLight = new THREE.DirectionalLight(0xffffff, 2.2);
keyLight.position.set(180, 240, 160);
scene.add(keyLight);

const grid = new THREE.GridHelper(520, 26, 0x8aa0b6, 0xcbd5df);
grid.position.y = -70;
scene.add(grid);

let currentModel = null;
renderModel({ geometryType: "box", parameters: { length: 180, width: 46, height: 70 } });

function resize() {
  const rect = viewer.getBoundingClientRect();
  renderer.setSize(rect.width, rect.height);
  camera.aspect = rect.width / Math.max(rect.height, 1);
  camera.updateProjectionMatrix();
}

function animate() {
  requestAnimationFrame(animate);
  controls.update();
  renderer.render(scene, camera);
}

window.addEventListener("resize", resize);
resize();
animate();

form.addEventListener("submit", async (event) => {
  event.preventDefault();
  await runPipeline();
});

document.querySelectorAll("[data-prompt]").forEach((button) => {
  button.addEventListener("click", () => {
    requirement.value = button.dataset.prompt;
  });
});

async function runPipeline() {
  setBusy(true);
  setStage("AI");
  addLog("Submitting requirement to pipeline...");

  try {
    const response = await fetch("/api/run", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        requirement: requirement.value,
        runFea: runFea.checked,
      }),
    });
    const data = await response.json();
    if (!response.ok || !data.success) {
      throw new Error(data.message || "Pipeline failed");
    }
    setStage("导出");
    updateResult(data);
    renderModel(data);
    addLog(`Pipeline completed: ${data.stepFile}`);
    setStatus("完成", "ready");
  } catch (error) {
    addLog(`ERROR: ${error.message}`);
    setStatus("失败", "error");
  } finally {
    setBusy(false);
  }
}

function updateResult(data) {
  fields.title.textContent = data.title || "Generated Design";
  fields.domain.textContent = data.domain || "-";
  fields.geometryType.textContent = data.geometryType || "-";
  fields.material.textContent = data.material || "-";
  fields.score.textContent = Number.isFinite(data.score) ? data.score.toFixed(1) : "-";
  fields.iterations.textContent = Number.isFinite(data.iterations) ? String(data.iterations) : "-";
  fields.safetyFactor.textContent = data.safetyFactor ? data.safetyFactor.toFixed(2) : "-";

  fields.paramList.innerHTML = "";
  const entries = Object.entries(data.parameters || {});
  if (entries.length === 0) {
    fields.paramList.innerHTML = `<div class="empty">无优化变量</div>`;
  } else {
    for (const [name, value] of entries) {
      const item = document.createElement("div");
      item.className = "param-item";
      item.innerHTML = `<span>${name}</span><span class="param-value">${Number(value).toFixed(2)} mm</span>`;
      fields.paramList.appendChild(item);
    }
  }

  downloadLink.href = data.stepDownloadUrl || "#";
  downloadLink.classList.toggle("disabled", !data.stepDownloadUrl);
  downloadLink.setAttribute("aria-disabled", data.stepDownloadUrl ? "false" : "true");
}

function renderModel(data) {
  if (currentModel) {
    scene.remove(currentModel);
  }

  const params = data.parameters || {};
  const type = (data.geometryType || "box").toLowerCase();
  currentModel = new THREE.Group();

  const material = new THREE.MeshStandardMaterial({
    color: 0x7f9db8,
    metalness: 0.32,
    roughness: 0.42,
  });
  const edgeMaterial = new THREE.LineBasicMaterial({ color: 0x21313f });

  let mesh;
  if (type.includes("cylinder") || type.includes("shaft")) {
    const length = clamp(params.length || 220, 60, 500);
    const radius = clamp((params.diameter || params.radius || 40) / 2, 8, 90);
    mesh = new THREE.Mesh(new THREE.CylinderGeometry(radius, radius, length, 48), material);
    mesh.rotation.z = Math.PI / 2;
  } else if (type.includes("ibeam")) {
    mesh = makeIBeam(params, material);
  } else {
    const length = clamp(params.length || 180, 60, 520);
    const width = clamp(params.width || 46, 16, 180);
    const height = clamp(params.height || 70, 16, 220);
    mesh = new THREE.Mesh(new THREE.BoxGeometry(length, height, width), material);
  }

  currentModel.add(mesh);
  if (!mesh.isGroup) {
    currentModel.add(new THREE.LineSegments(edgesFor(mesh), edgeMaterial));
  }
  scene.add(currentModel);
  controls.target.set(0, 0, 0);
}

function makeIBeam(params, material) {
  const length = clamp(params.length || 240, 80, 520);
  const width = clamp(params.width || 80, 24, 180);
  const height = clamp(params.height || 120, 36, 240);
  const flange = Math.max(height * 0.14, 8);
  const web = Math.max(width * 0.22, 8);
  const group = new THREE.Group();
  const pieces = [
    [length, flange, width, 0, height / 2 - flange / 2, 0],
    [length, flange, width, 0, -height / 2 + flange / 2, 0],
    [length, height - flange * 2, web, 0, 0, 0],
  ];
  for (const [lx, ly, lz, x, y, z] of pieces) {
    const part = new THREE.Mesh(new THREE.BoxGeometry(lx, ly, lz), material);
    part.position.set(x, y, z);
    group.add(part);
    group.add(new THREE.LineSegments(edgesFor(part), new THREE.LineBasicMaterial({ color: 0x21313f })));
  }
  return group;
}

function edgesFor(mesh) {
  mesh.updateMatrix();
  const edgeGeometry = new THREE.EdgesGeometry(mesh.geometry);
  edgeGeometry.applyMatrix4(mesh.matrix);
  return edgeGeometry;
}

function setBusy(isBusy) {
  runButton.disabled = isBusy;
  setStatus(isBusy ? "运行中" : "待命", isBusy ? "" : "ready");
}

function setStatus(text, state) {
  statusText.textContent = text;
  statusDot.className = `status-dot ${state || ""}`;
}

function setStage(name) {
  [...stageStrip.children].forEach((item) => {
    item.classList.toggle("active", item.textContent === name);
  });
}

function addLog(message) {
  const row = document.createElement("div");
  row.textContent = `[${new Date().toLocaleTimeString()}] ${message}`;
  log.prepend(row);
}

function clamp(value, min, max) {
  return Math.max(min, Math.min(max, Number(value) || min));
}
