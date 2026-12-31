// Sound on its way to the engine: 16,000 samples a second. Used by the page part and by the engine's page.
globalThis.BloodSound ??= class {
  /** Takes the sound of `stream` in, and gives it on about four times a second. `loud` plays it as well. */
  constructor(stream, give, loud = false) {
    this.box = new AudioContext();
    this.step = this.box.sampleRate / 16000;
    this.reach = Math.ceil(8 * this.step);
    this.have = new Float32Array(this.reach);
    this.at = this.reach;
    this.waiting = [];
    this.n = 0;
    this.from = this.box.createMediaStreamSource(stream);
    this.tap = this.box.createScriptProcessor(4096, 1, 1);
    this.tap.onaudioprocess = e => {
      this.waiting.push(this.slower(e.inputBuffer.getChannelData(0)));
      this.n += this.waiting.at(-1).length;
      if (this.n < 4000) return;
      const all = new Int16Array(this.n);
      let at = 0;
      for (const s of this.waiting) { all.set(s, at); at += s.length; }
      this.waiting = [];
      this.n = 0;
      give(all);
    };
    this.from.connect(this.tap);
    this.tap.connect(this.box.destination);
    if (loud) this.from.connect(this.box.destination);
    this.box.resume();
  }

  /** Brings sound to the rate that speech is heard at. What is too high to be kept is taken out first. */
  slower(more) {
    const all = new Float32Array(this.have.length + more.length), out = [];
    all.set(this.have);
    all.set(more, this.have.length);
    for (; this.at + this.reach < all.length; this.at += this.step) {
      const whole = Math.floor(this.at);
      let sum = 0, weight = 0;
      for (let i = whole - this.reach + 1; i <= whole + this.reach; i++) {
        const x = (i - this.at) / this.step, y = Math.PI * x;
        if (Math.abs(x) >= 8) continue;
        const w = (y === 0 ? 1 : Math.sin(y) / y) * (0.5 + 0.5 * Math.cos(y / 8));
        sum += w * all[i];
        weight += w;
      }
      out.push(Math.max(-1, Math.min(1, sum / weight)) * 32767);
    }
    const done = Math.floor(this.at) - this.reach;
    this.have = all.slice(done);
    this.at -= done;
    return Int16Array.from(out);
  }

  close() { this.tap.onaudioprocess = null; this.box.close(); }

  static pack(sound) {
    const b = new Uint8Array(sound.buffer, sound.byteOffset, sound.byteLength);
    let s = "";
    for (let i = 0; i < b.length; i += 8192) s += String.fromCharCode(...b.subarray(i, i + 8192));
    return btoa(s);
  }
  static unpack(text) { const s = atob(text), b = new Uint8Array(s.length); for (let i = 0; i < s.length; i++) b[i] = s.charCodeAt(i); return new Int16Array(b.buffer); }
  static level(sound) { let sum = 0; for (const v of sound) sum += v * v; return Math.min(1, Math.sqrt(Math.sqrt(sum / (sound.length || 1)) / 32768) * 2.2); }
};
