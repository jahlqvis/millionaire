// Generate original, short PCM effects and seamless chiptune music loops without third-party audio assets.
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
  game_complete: [[523.25, 0.10], [659.25, 0.10], [783.99, 0.10], [1046.5, 0.14], [1318.5, 0.16], [1568, 0.24]],
  timer_tick: [[1175, 0.045]],
  timer_tick_urgent: [[1568, 0.05]],
  turn_start: [[523.25, 0.08], [659.25, 0.10]],
  time_up: [[392, 0.12], [311.13, 0.14], [233.08, 0.24]],
  lifeline_used: [[880, 0.06], [1175, 0.06], [1568, 0.12]],
};

const PITCH = {
  A4: 69, B4: 71,
  C5: 72, D5: 74, E5: 76, F5: 77, G5: 79, A5: 81, B5: 83, C6: 84, D6: 86,
};
const BASS_BY_CHORD = {
  C: [48, 55, 48, 55],
  G: [43, 50, 43, 50],
  Am: [45, 52, 45, 52],
  F: [41, 48, 41, 48],
};
const ARP_BY_CHORD = {
  C: [60, 64, 67, 72],
  G: [55, 59, 62, 67],
  Am: [57, 60, 64, 69],
  F: [53, 57, 60, 65],
};

// ~30 s happy loop in C major at 126 BPM (A section + variation).
const GAMEPLAY_TUNE = {
  bpm: 126, // 22050 * 60 / 126 = 10500 samples per beat exactly
  chords: ["C", "G", "Am", "F", "C", "G", "F", "G", "C", "Am", "F", "G", "C", "Am", "F", "G"],
  melody: [
    [["E5", 1], ["G5", 1], ["C6", 1], ["G5", 1], ["E5", 1], ["D5", 1], ["C5", 1], ["D5", 1]],
    [["D5", 1], ["G5", 1], ["B5", 1], ["A5", 1], ["G5", 1], ["D5", 1], ["B4", 1], ["D5", 1]],
    [["C5", 1], ["E5", 1], ["A5", 1], ["E5", 1], ["C5", 1], ["E5", 1], ["A5", 1], ["G5", 1]],
    [["F5", 1], ["A5", 1], ["C6", 1], ["A5", 1], ["F5", 1], ["E5", 1], ["F5", 1], ["A5", 1]],
    [["G5", 1], ["E5", 1], ["C5", 1], ["E5", 1], ["G5", 1], ["A5", 1], ["G5", 1], ["E5", 1]],
    [["D5", 1], ["E5", 1], ["G5", 1], ["B5", 1], ["A5", 1], ["G5", 1], ["E5", 1], ["D5", 1]],
    [["C5", 1], ["F5", 1], ["A5", 1], ["C6", 1], ["A5", 1], ["G5", 1], ["F5", 1], ["E5", 1]],
    [["D5", 1], ["G5", 1], ["B5", 1], ["D5", 1], ["B5", 1], ["A5", 1], ["G5", 2]],
    [["C5", 1], ["E5", 1], ["G5", 1], ["C6", 1], ["B5", 1], ["G5", 1], ["E5", 1], ["G5", 1]],
    [["A5", 1], ["C6", 1], ["E5", 1], ["A5", 1], ["G5", 1], ["E5", 1], ["C5", 1], ["E5", 1]],
    [["F5", 1], ["A5", 1], ["C6", 1], ["F5", 1], ["E5", 1], ["C5", 1], ["A4", 1], ["C5", 1]],
    [["B4", 1], ["D5", 1], ["G5", 1], ["B5", 1], ["A5", 1], ["G5", 1], ["D5", 1], ["B4", 1]],
    [["E5", 1], ["G5", 1], ["C6", 1], ["E5", 1], ["G5", 1], ["C6", 1], ["E5", 1], ["G5", 1]],
    [["A5", 1], ["G5", 1], ["E5", 1], ["C5", 1], ["D5", 1], ["E5", 1], ["G5", 1], ["E5", 1]],
    [["F5", 1], ["E5", 1], ["D5", 1], ["A4", 1], ["C5", 1], ["F5", 1], ["A5", 1], ["C6", 1]],
    [["B5", 1], ["A5", 1], ["G5", 1], ["D5", 1], ["B5", 1], ["A5", 1], ["G5", 2]],
  ],
};

// ~13 s faster, slightly tenser loop in A minor at 150 BPM for tie-breakers.
const TIEBREAK_TUNE = {
  bpm: 150, // 22050 * 60 / 150 = 8820 samples per beat exactly
  chords: ["Am", "F", "C", "G", "Am", "F", "G", "G"],
  melody: [
    [["A5", 1], ["E5", 1], ["C5", 1], ["E5", 1], ["A5", 1], ["B5", 1], ["C6", 1], ["B5", 1]],
    [["A5", 1], ["F5", 1], ["C5", 1], ["F5", 1], ["A5", 1], ["G5", 1], ["F5", 1], ["E5", 1]],
    [["G5", 1], ["E5", 1], ["C5", 1], ["E5", 1], ["G5", 1], ["A5", 1], ["G5", 1], ["E5", 1]],
    [["D5", 1], ["G5", 1], ["B5", 1], ["A5", 1], ["G5", 1], ["D5", 1], ["B4", 1], ["D5", 1]],
    [["C5", 1], ["E5", 1], ["A5", 1], ["C6", 1], ["B5", 1], ["A5", 1], ["E5", 1], ["A5", 1]],
    [["F5", 1], ["A5", 1], ["C6", 1], ["A5", 1], ["G5", 1], ["F5", 1], ["E5", 1], ["F5", 1]],
    [["G5", 1], ["B5", 1], ["D6", 1], ["B5", 1], ["A5", 1], ["G5", 1], ["E5", 1], ["D5", 1]],
    [["G5", 1], ["B5", 1], ["A5", 1], ["G5", 1], ["E5", 1], ["D5", 1], ["G5", 1], ["B5", 1]],
  ],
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

// Notes are quantized to whole sixteenth notes so the loop length is an exact number
// of samples and loops without drift.
function chiptuneLoopSamples(tune) {
  const samplesPerBeat = (sampleRate * 60) / tune.bpm;
  const samplesPerEighth = samplesPerBeat / 2;
  const samplesPerSixteenth = samplesPerBeat / 4;
  const samplesPerBar = samplesPerBeat * 4;
  const bars = tune.melody.length;
  const total = samplesPerBar * bars;
  const mix = new Float64Array(total);
  const frequencyOf = (midi) => 440 * Math.pow(2, (midi - 69) / 12);

  const addTone = (start, duration, midi, amplitude, waveform, duty = 0.5, release = 0.025) => {
    const end = Math.min(total, start + duration);
    const frequency = frequencyOf(midi);
    for (let index = start; index < end; index++) {
      const elapsed = (index - start) / sampleRate;
      const remaining = (end - index) / sampleRate;
      const attackGain = Math.min(1, elapsed / 0.004);
      const decayGain = 0.72 + 0.28 * Math.exp(-elapsed / 0.07);
      const releaseGain = Math.min(1, remaining / release);
      const phase = (elapsed * frequency) % 1;
      let value;
      if (waveform === "square") {
        value = (phase < duty ? 1 : -1) - (2 * duty - 1); // zero-mean pulse
      } else if (waveform === "triangle") {
        value = 1 - 4 * Math.abs(phase - 0.5);
      } else {
        value = Math.sin(2 * Math.PI * phase);
      }
      mix[index] += value * amplitude * attackGain * decayGain * releaseGain;
    }
  };

  let noiseSeed = 0x12345678;
  const nextNoise = () => {
    noiseSeed ^= noiseSeed << 13;
    noiseSeed ^= noiseSeed >>> 17;
    noiseSeed ^= noiseSeed << 5;
    return ((noiseSeed >>> 0) / 0xffffffff) * 2 - 1;
  };
  const addNoise = (start, duration, amplitude, decay) => {
    const end = Math.min(total, start + duration);
    for (let index = start; index < end; index++) {
      const elapsed = (index - start) / sampleRate;
      mix[index] += nextNoise() * amplitude * Math.exp(-elapsed / decay);
    }
  };

  for (let bar = 0; bar < bars; bar++) {
    const barStart = bar * samplesPerBar;

    let melodyCursor = barStart;
    for (const [name, eighths] of tune.melody[bar]) {
      const duration = eighths * samplesPerEighth;
      addTone(melodyCursor, duration, PITCH[name], 0.30, "square", 0.25, 0.03);
      melodyCursor += duration;
    }

    const chord = tune.chords[bar];
    const bass = BASS_BY_CHORD[chord];
    for (let beat = 0; beat < 4; beat++) {
      addTone(barStart + beat * samplesPerBeat, samplesPerBeat, bass[beat], 0.40, "triangle", 0.5, 0.03);
    }

    const arp = ARP_BY_CHORD[chord];
    for (let step = 0; step < 16; step++) {
      addTone(
        barStart + step * samplesPerSixteenth,
        samplesPerSixteenth,
        arp[step % arp.length],
        0.10,
        "square",
        0.5,
        0.01,
      );
    }

    for (let eighth = 0; eighth < 8; eighth++) {
      addNoise(barStart + eighth * samplesPerEighth, Math.round(0.035 * sampleRate), 0.06, 0.012);
    }
    for (const eighth of [2, 6]) {
      addNoise(barStart + eighth * samplesPerEighth, Math.round(0.12 * sampleRate), 0.12, 0.05);
    }
  }

  let peak = 0;
  for (let index = 0; index < total; index++) {
    peak = Math.max(peak, Math.abs(mix[index]));
  }
  const gain = (0.30 * 32767) / (peak || 1);
  const samples = new Array(total);
  for (let index = 0; index < total; index++) {
    samples[index] = Math.round(mix[index] * gain);
  }
  return samples;
}

mkdirSync(output, { recursive: true });
for (const [name, notes] of Object.entries(effects)) {
  writeFileSync(resolve(output, `${name}.wav`), encodeWav(effectSamples(notes)));
}
writeFileSync(resolve(output, "music_ambient.wav"), encodeWav(chiptuneLoopSamples(GAMEPLAY_TUNE)));
writeFileSync(resolve(output, "music_tiebreak.wav"), encodeWav(chiptuneLoopSamples(TIEBREAK_TUNE)));
