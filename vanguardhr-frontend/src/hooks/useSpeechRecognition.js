import { useCallback, useEffect, useRef, useState } from 'react';

const Recognition = typeof window === 'undefined'
  ? undefined
  : (window.SpeechRecognition || window.webkitSpeechRecognition);

// Turns speech into text in the browser. onFinalText is called once for every finished sentence.
export function useSpeechRecognition({ lang = 'en-IN', onFinalText }) {
  const [listening, setListening] = useState(false);
  const [interim, setInterim] = useState('');
  const [error, setError] = useState('');
  const recognitionRef = useRef(null);
  const wantedRef = useRef(false);
  const onFinalRef = useRef(onFinalText);

  useEffect(() => {
    onFinalRef.current = onFinalText;
  });

  const supported = Boolean(Recognition);

  const stop = useCallback(() => {
    wantedRef.current = false;
    recognitionRef.current?.stop();
    setInterim('');
  }, []);

  const start = useCallback(() => {
    if (!Recognition) {
      setError('unsupported');
      return;
    }
    setError('');
    wantedRef.current = true;

    const recognition = new Recognition();
    recognition.lang = lang;
    recognition.continuous = true;
    recognition.interimResults = true;

    recognition.onstart = () => setListening(true);

    recognition.onresult = (event) => {
      let interimText = '';
      for (let i = event.resultIndex; i < event.results.length; i += 1) {
        const result = event.results[i];
        const text = result[0].transcript.trim();
        if (result.isFinal) {
          if (text) onFinalRef.current?.(text);
        } else {
          interimText += text + ' ';
        }
      }
      setInterim(interimText.trim());
    };

    recognition.onerror = (event) => {
      if (event.error === 'no-speech' || event.error === 'aborted') return;
      setError(event.error);
      // These will not fix themselves, so stop trying to restart.
      if (['not-allowed', 'service-not-allowed', 'audio-capture', 'network'].includes(event.error)) {
        wantedRef.current = false;
      }
    };

    recognition.onend = () => {
      setListening(false);
      setInterim('');
      if (wantedRef.current) {
        // The browser ends a session after a long pause. Start again while the interview is running.
        setTimeout(() => {
          if (!wantedRef.current) return;
          try {
            recognition.start();
          } catch {
            // It was already starting.
          }
        }, 300);
      }
    };

    recognitionRef.current = recognition;
    try {
      recognition.start();
    } catch {
      setError('start-failed');
    }
  }, [lang]);

  useEffect(() => () => {
    wantedRef.current = false;
    recognitionRef.current?.abort?.();
  }, []);

  return { supported, listening, interim, error, start, stop };
}