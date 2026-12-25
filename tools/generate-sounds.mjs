// Generate original, short PCM effects and a seamless ambient loop without third-party audio assets.
// Run from any directory with: node tools/generate-sounds.mjs
import { mkdirSync, writeFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "..");
const output = resolve(root, "core/core-audio/src/main/res/raw");
const sampleRate = 22050;
const effects = {
  answer_selected: [[740, 0.09]],
  answer_correct: [[660, 0.10], [880, 0.16]],
  answer_wrong: [[330, 0.14], [220, 0.20]],
  game_complete: [[523.25, 0.12], [659.25, 0.12], [783.99, 0.12], [1046.5, 0.28]],
  timer_tick: [[1175, 0.045]],
};

function encodeWav(samples) {
  const buffer = Buffer.alloc(44 + samples.length * 2);
  buffer.write("RIFF", 0);
  buffer.writeUInt32LE(buffer.length - 8, 4);
  buffer.write("WAVEfmt ", 8);
  buffer.writeUInt32LE(16, 16);
  buffer.writeUInt16LE(1, 20);
  buffer.writeUInt16LE(1, 22);
  buffer.writeUInt32LE(sampleRate, 24);
  buffer.writeUInt32LE(sampleRate * 2, 28);
  buffer.writeUInt16LE(2, 32);
  buffer.writeUInt16LE(16, 34);
  buffer.write("data", 36);
  buffer.writeUInt32LE(samples.length * 2, 40);
  samples.forEach((sample, index) => buffer.writeInt16LE(sample, 44 + index * 2));
  return buffer;
}

function effectSamples(notes) {
  const samples = [];
  for (const [frequency, duration] of notes) {
    const count = Math.round(sampleRate * duration);
    for (let index = 0; index < count; index++) {
      const time = index / sampleRate;
      const fadeIn = Math.min(1, time / 0.008);
      const fadeOut = Math.min(1, (count - index - 1) / (sampleRate * 0.03));
      const tone = Math.sin(2 * Math.PI * frequency * time);
      samples.push(Math.round(tone * fadeIn * fadeOut * 0.3 * 32767));
    }
  }
  return samples;
}

// Seamless 8-second loop. Every component frequency is a multiple of 0.125 Hz so it
// completes a whole number of cycles over the loop, and the swell envelope is periodic,
// so the last sample flows into the first without a click (no fades needed).
function ambientLoopSamples() {
  const durationSeconds = 8;
  const total = sampleRate * durationSeconds;
  const voices = [
    { frequency: 110.0, amplitude: 0.10 }, // A2 drone
    { frequency: 110.5, amplitude: 0.05 }, // slow-beating partner
    { frequency: 164.875, amplitude: 0.07 }, // E3 fifth
    { frequency: 220.0, amplitude: 0.05 }, // A3 octave
    { frequency: 130.75, amplitude: 0.04 }, // C3 minor third
    { frequency: 329.5, amplitude: 0.025 }, // E4 shimmer
  ];
  const raw = new Array(total);
  let peak = 0;
  for (let index = 0; index < total; index++) {
    const time = index / sampleRate;
    let value = 0;
    for (const voice of voices) {
      value += Math.sin(2 * Math.PI * voice.frequency * time) * voice.amplitude;
    }
    const swell = 0.8 + 0.2 * Math.sin((2 * Math.PI * time) / durationSeconds);
    value *= swell;
    raw[index] = value;
    peak = Math.max(peak, Math.abs(value));
  }
  const gain = (0.25 * 32767) / (peak || 1);
  return raw.map((value) => Math.round(value * gain));
}

mkdirSync(output, { recursive: true });
for (const [name, notes] of Object.entries(effects)) {
  writeFileSync(resolve(output, `${name}.wav`), encodeWav(effectSamples(notes)));
}
writeFileSync(resolve(output, "music_ambient.wav"), encodeWav(ambientLoopSamples()));
