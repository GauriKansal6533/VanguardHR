import { useCallback, useEffect, useRef, useState } from 'react';

export function useMicrophone() {
  const [status, setStatus] = useState('idle');
  const [analyser, setAnalyser] = useState(null);
  const streamRef = useRef(null);
  const contextRef = useRef(null);
  const mountedRef = useRef(true);

  const stop = useCallback(() => {
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((track) => track.stop());
      streamRef.current = null;
    }
    if (contextRef.current) {
      contextRef.current.close();
      contextRef.current = null;
    }
    setAnalyser(null);
    setStatus('idle');
  }, []);

  const start = useCallback(async () => {
    const AudioContextClass = window.AudioContext || window.webkitAudioContext;
    if (!navigator.mediaDevices?.getUserMedia || !AudioContextClass) {
      setStatus('unsupported');
      return false;
    }

    setStatus('requesting');
    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        audio: { echoCancellation: true, noiseSuppression: true },
      });

      if (!mountedRef.current) {
        stream.getTracks().forEach((track) => track.stop());
        return false;
      }

      const context = new AudioContextClass();
      await context.resume();

      const source = context.createMediaStreamSource(stream);
      const node = context.createAnalyser();
      node.fftSize = 1024;
      node.smoothingTimeConstant = 0.8;
      // Deliberately not connected to context.destination, so the
      // microphone is never played back through the speakers.
      source.connect(node);

      streamRef.current = stream;
      contextRef.current = context;
      setAnalyser(node);
      setStatus('live');
      return true;
    } catch (err) {
      if (err?.name === 'NotAllowedError') setStatus('denied');
      else if (err?.name === 'NotFoundError') setStatus('missing');
      else setStatus('error');
      return false;
    }
  }, []);

  const setMuted = useCallback((muted) => {
    streamRef.current?.getAudioTracks().forEach((track) => {
      track.enabled = !muted;
    });
  }, []);

  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
      stop();
    };
  }, [stop]);

  return { status, analyser, start, stop, setMuted };
}