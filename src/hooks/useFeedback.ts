import { useCallback, useRef } from 'react';

export function useFeedback(soundOn: boolean) {
  const audioCtxRef = useRef<AudioContext | null>(null);

  return useCallback(
    (kind: 'tap' | 'eq' | 'del' = 'tap') => {
      if (typeof navigator !== 'undefined' && navigator.vibrate) {
        try {
          navigator.vibrate(kind === 'eq' ? 10 : 5);
        } catch {
          // Ignore vibrate restrictions
        }
      }
      if (!soundOn) return;
      try {
        if (!audioCtxRef.current) {
          const AC =
            window.AudioContext ||
            (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
          if (!AC) return;
          audioCtxRef.current = new AC();
        }
        const ctx = audioCtxRef.current;
        if (ctx.state === 'suspended') ctx.resume();
        const now = ctx.currentTime;
        const osc = ctx.createOscillator();
        const gain = ctx.createGain();
        osc.type = kind === 'eq' ? 'triangle' : 'sine';
        const freq = kind === 'eq' ? 520 : kind === 'del' ? 210 : 340;
        osc.frequency.setValueAtTime(freq, now);
        osc.frequency.exponentialRampToValueAtTime(kind === 'eq' ? 260 : 95, now + 0.025);
        gain.gain.setValueAtTime(0.038, now);
        gain.gain.exponentialRampToValueAtTime(0.001, now + 0.03);
        osc.connect(gain);
        gain.connect(ctx.destination);
        osc.start(now);
        osc.stop(now + 0.032);
      } catch {
        // Ignore audio errors
      }
    },
    [soundOn]
  );
}
