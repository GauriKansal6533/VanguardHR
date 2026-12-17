import { useEffect, useRef } from 'react';

const BAR_WIDTH = 4;
const BAR_GAP = 3;
const SPEAKING_THRESHOLD = 0.04;
const HOLD_MS = 450;

function readColors() {
  const styles = getComputedStyle(document.documentElement);
  return {
    accent: styles.getPropertyValue('--color-accent').trim() || '#10B981',
    muted: styles.getPropertyValue('--color-text-muted').trim() || '#64748B',
    line: styles.getPropertyValue('--color-border').trim() || '#E2E8F0',
  };
}

export default function AudioWaveform({ analyser, active, onActivityChange }) {
  const canvasRef = useRef(null);
  const onActivityRef = useRef(onActivityChange);

  useEffect(() => {
    onActivityRef.current = onActivityChange;
  });

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return undefined;
    const context = canvas.getContext('2d');

    const live = Boolean(analyser) && active;
    const wave = live ? new Uint8Array(analyser.fftSize) : null;
    const bins = live ? new Uint8Array(analyser.frequencyBinCount) : null;
    // Voice energy sits mostly below 4 kHz, so only those bins are drawn.
    const binWidth = live ? analyser.context.sampleRate / analyser.fftSize : 1;
    const voiceBins = live ? Math.min(bins.length, Math.floor(4000 / binWidth)) : 0;

    let colors = readColors();
    let frame = 0;
    let rafId = 0;
    let speaking = false;
    let lastLoud = -Infinity;

    const resize = () => {
      const ratio = window.devicePixelRatio || 1;
      canvas.width = Math.floor(canvas.clientWidth * ratio);
      canvas.height = Math.floor(canvas.clientHeight * ratio);
      context.setTransform(ratio, 0, 0, ratio, 0, 0);
    };

    const paint = (time) => {
      const width = canvas.clientWidth;
      const height = canvas.clientHeight;
      const mid = height / 2;

      context.clearRect(0, 0, width, height);
      context.fillStyle = colors.line;
      context.fillRect(0, mid - 0.5, width, 1);

      if (!live) return;

      analyser.getByteFrequencyData(bins);
      analyser.getByteTimeDomainData(wave);

      let sum = 0;
      for (let i = 0; i < wave.length; i += 1) {
        const sample = (wave[i] - 128) / 128;
        sum += sample * sample;
      }
      const rms = Math.sqrt(sum / wave.length);

      if (rms > SPEAKING_THRESHOLD) lastLoud = time;
      const nowSpeaking = time - lastLoud < HOLD_MS;
      if (nowSpeaking !== speaking) {
        speaking = nowSpeaking;
        onActivityRef.current?.(speaking);
      }

      const step = BAR_WIDTH + BAR_GAP;
      const barCount = Math.floor(width / step);
      const offset = (width - (barCount * step - BAR_GAP)) / 2;
      const halfSpan = (barCount - 1) / 2 || 1;

      context.fillStyle = speaking ? colors.accent : colors.muted;
      for (let i = 0; i < barCount; i += 1) {
        // Mirrored around the centre: low frequencies in the middle, high at the edges.
        const distance = Math.abs(i - (barCount - 1) / 2) / halfSpan;
        const bin = Math.min(voiceBins - 1, Math.floor(distance * voiceBins));
        const barHeight = Math.max(2, (bins[bin] / 255) * height * 0.9);
        context.fillRect(offset + i * step, mid - barHeight / 2, BAR_WIDTH, barHeight);
      }
    };

    resize();

    const observer = new ResizeObserver(() => {
      resize();
      if (!live) paint(0);
    });
    observer.observe(canvas);

    if (live) {
      const tick = (time) => {
        frame += 1;
        if (frame % 60 === 0) colors = readColors(); // pick up theme changes
        paint(time);
        rafId = requestAnimationFrame(tick);
      };
      rafId = requestAnimationFrame(tick);
    } else {
      paint(0);
    }

    return () => {
      cancelAnimationFrame(rafId);
      observer.disconnect();
      if (speaking) onActivityRef.current?.(false);
    };
  }, [analyser, active]);

  return <canvas ref={canvasRef} className="waveform-canvas" aria-hidden="true" />;
}