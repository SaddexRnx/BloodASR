// Hands the sound of the microphone to the page, about 12 times a second.
registerProcessor("mic", class extends AudioWorkletProcessor {
  constructor() { super(); this.held = []; this.n = 0; }
  process([input]) {
    if (input[0]) { this.held.push(input[0].slice()); this.n += input[0].length; }
    if (this.n >= sampleRate / 12) { this.port.postMessage(this.held); this.held = []; this.n = 0; }
    return true;
  }
});
