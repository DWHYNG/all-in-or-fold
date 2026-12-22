/* End-to-end encryption for All in or Fold.
 *
 * - A random 256-bit master key is created on the user's device. It never leaves the device unwrapped.
 * - The server stores it only wrapped (AES-256-GCM) under a key derived with PBKDF2-SHA256 from the password,
 *   and again under one derived from the recovery code.
 * - Records are AES-256-GCM encrypted; their ids are HMACs, so symbols and years do not show in the database.
 */
(function (root) {
  'use strict';
  const C = root.crypto, te = new TextEncoder(), td = new TextDecoder();
  const ITER = 600000, ALPHA = '0123456789ABCDEFGHJKMNPQRSTVWXYZ';
  const b64 = u => { u = new Uint8Array(u); let s = ''; for (let i = 0; i < u.length; i += 8192) s += String.fromCharCode.apply(null, u.subarray(i, i + 8192)); return btoa(s); };
  const unb = s => Uint8Array.from(atob(s), c => c.charCodeAt(0));
  const rnd = n => C.getRandomValues(new Uint8Array(n));

  async function stretch(secret, salt, iter) {
    const k = await C.subtle.importKey('raw', te.encode(secret.normalize('NFC')), 'PBKDF2', false, ['deriveKey']);
    return C.subtle.deriveKey({ name: 'PBKDF2', hash: 'SHA-256', salt, iterations: iter }, k, { name: 'AES-GCM', length: 256 }, false, ['encrypt', 'decrypt']);
  }
  async function wrap(master, secret, aad) {
    const salt = rnd(16), iv = rnd(12), k = await stretch(secret, salt, ITER);
    return { salt: b64(salt), it: ITER, iv: b64(iv), ct: b64(await C.subtle.encrypt({ name: 'AES-GCM', iv, additionalData: te.encode(aad) }, k, master)) };
  }
  /** Resolves to the master key, or null when the secret is wrong. */
  async function unwrap(w, secret, aad) {
    const k = await stretch(secret, unb(w.salt), w.it);
    try { return new Uint8Array(await C.subtle.decrypt({ name: 'AES-GCM', iv: unb(w.iv), additionalData: te.encode(aad) }, k, unb(w.ct))); } catch (e) { return null; }
  }
  const newCode = () => Array.from(rnd(25), b => ALPHA[b & 31]).join('').replace(/(.{5})(?=.)/g, '$1-');
  const cleanCode = s => String(s).toUpperCase().replace(/O/g, '0').replace(/[IL]/g, '1').replace(/[^0-9A-Z]/g, '');
  async function keyId(master) { return b64(await C.subtle.digest('SHA-256', new Uint8Array([...te.encode('aiof-kid'), ...master]))).slice(0, 16); }

  async function open(master, uid) {
    const base = await C.subtle.importKey('raw', master, 'HKDF', false, ['deriveKey']);
    const hk = info => ({ name: 'HKDF', hash: 'SHA-256', salt: new Uint8Array(0), info: te.encode(info) });
    const enc = await C.subtle.deriveKey(hk('aiof-data'), base, { name: 'AES-GCM', length: 256 }, false, ['encrypt', 'decrypt']);
    const mac = await C.subtle.deriveKey(hk('aiof-id'), base, { name: 'HMAC', hash: 'SHA-256', length: 256 }, false, ['sign']);
    const aad = (c, d) => te.encode(uid + '/' + c + '/' + d);
    return {
      async docId(c, id) { return b64(await C.subtle.sign('HMAC', mac, te.encode(c + '/' + id))).slice(0, 27).replace(/\+/g, '-').replace(/\//g, '_'); },
      async seal(c, o) {
        const d = await this.docId(c, o.id), iv = rnd(12);
        let s = JSON.stringify(o), n = te.encode(s).length; s += ' '.repeat((256 - n % 256) % 256); // hide the exact length
        return { doc: d, data: { e: 1, iv: b64(iv), ct: b64(await C.subtle.encrypt({ name: 'AES-GCM', iv, additionalData: aad(c, d) }, enc, te.encode(s))) } };
      },
      async open(c, d, x) { return JSON.parse(td.decode(await C.subtle.decrypt({ name: 'AES-GCM', iv: unb(x.iv), additionalData: aad(c, d) }, enc, unb(x.ct)))); }
    };
  }
  root.Vault = { newMaster: () => rnd(32), wrap, unwrap, newCode, cleanCode, keyId, open, b64, unb, sealed: x => !!x && x.e === 1 && typeof x.ct === 'string' };
})(typeof window !== 'undefined' ? window : globalThis);
