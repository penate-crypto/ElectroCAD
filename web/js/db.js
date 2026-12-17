// Almacenamiento local con IndexedDB (sin servidor). Los datos quedan en el dispositivo.
const DB_NAME = 'electrocad';
const DB_VERSION = 1;
export const STORES = ['plans', 'loads', 'budgets', 'projects', 'history'];
let dbPromise = null;

function open() {
  if (!dbPromise) {
    dbPromise = new Promise((resolve, reject) => {
      if (!('indexedDB' in window)) return reject(new Error('Este navegador no permite guardar datos (IndexedDB).'));
      const req = indexedDB.open(DB_NAME, DB_VERSION);
      req.onupgradeneeded = () => {
        const db = req.result;
        STORES.forEach((s) => { if (!db.objectStoreNames.contains(s)) db.createObjectStore(s, { keyPath: 'id' }); });
      };
      req.onsuccess = () => resolve(req.result);
      req.onerror = () => reject(req.error);
      req.onblocked = () => reject(new Error('Cierra las otras pestañas de ElectroCAD y recarga.'));
    });
  }
  return dbPromise;
}

function run(store, mode, fn) {
  return open().then((db) => new Promise((resolve, reject) => {
    const tx = db.transaction(store, mode);
    const req = fn(tx.objectStore(store));
    tx.oncomplete = () => resolve(req ? req.result : undefined);
    tx.onerror = () => reject(tx.error);
    tx.onabort = () => reject(tx.error);
  }));
}

export const db = {
  async all(store) {
    const list = (await run(store, 'readonly', (s) => s.getAll())) || [];
    return list.sort((a, b) => (b.updatedAt || 0) - (a.updatedAt || 0));
  },
  get: (store, id) => run(store, 'readonly', (s) => s.get(id)),
  async put(store, obj, touch = true) {
    if (touch) obj.updatedAt = Date.now();
    if (!obj.createdAt) obj.createdAt = Date.now();
    await run(store, 'readwrite', (s) => s.put(obj));
    return obj;
  },
  del: (store, id) => run(store, 'readwrite', (s) => s.delete(id)),
  clear: (store) => run(store, 'readwrite', (s) => s.clear()),
  async exportAll() {
    const out = { app: 'ElectroCAD', version: 1, exportedAt: new Date().toISOString(), settings: getSettings() };
    for (const s of STORES) out[s] = await db.all(s);
    return out;
  },
  async importAll(data) {
    if (!data || data.app !== 'ElectroCAD') throw new Error('El archivo no es un respaldo de ElectroCAD.');
    for (const s of STORES) {
      for (const item of data[s] || []) await db.put(s, item, false);
    }
    if (data.settings) saveSettings(data.settings);
  }
};

export const uid = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 8);

// ---- Ajustes (localStorage) ----
const SETTINGS_KEY = 'ecad.settings';
export const DEFAULT_SETTINGS = {
  theme: 'system',
  creator: { name: '', title: 'Técnico electricista', company: '', phone: '', email: '' },
  currency: 'Q',
  gridSize: 25,
  snap: true,
  pdf: { style: 'moderno', color: '#2563EB' },
  onboarded: false
};
export function getSettings() {
  try {
    const s = JSON.parse(localStorage.getItem(SETTINGS_KEY) || '{}');
    return { ...DEFAULT_SETTINGS, ...s, creator: { ...DEFAULT_SETTINGS.creator, ...(s.creator || {}) }, pdf: { ...DEFAULT_SETTINGS.pdf, ...(s.pdf || {}) } };
  } catch (e) {
    return { ...DEFAULT_SETTINGS };
  }
}
export function saveSettings(patch) {
  const next = { ...getSettings(), ...patch };
  localStorage.setItem(SETTINGS_KEY, JSON.stringify(next));
  return next;
}
