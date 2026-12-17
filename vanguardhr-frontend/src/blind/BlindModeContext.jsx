import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import apiClient from '../api/client';
import { useAuth } from '../auth/AuthContext';

const BlindModeContext = createContext({ blind: false, loaded: false, toggle: () => {} });

export function BlindModeProvider({ children }) {
  const { token } = useAuth();
  const [blind, setBlind] = useState(false);
  const [loaded, setLoaded] = useState(false);

  useEffect(() => {
    if (!token) return undefined;
    let ignore = false;
    async function load() {
      try {
        const response = await apiClient.get('/me');
        if (!ignore) {
          setBlind(response.data.blindMode);
          setLoaded(true);
        }
      } catch {
        // The switch stays disabled if the account cannot be loaded.
      }
    }
    load();
    return () => { ignore = true; };
  }, [token]);

  const toggle = useCallback(async () => {
    try {
      await apiClient.put('/me/blind-mode', { enabled: !blind });
      // The server applies the setting to every response, so reloading makes every screen fetch fresh, masked data.
      window.location.reload();
    } catch {
      // Nothing changed, so there is nothing to undo.
    }
  }, [blind]);

  const value = useMemo(() => ({ blind, loaded, toggle }), [blind, loaded, toggle]);

  return <BlindModeContext.Provider value={value}>{children}</BlindModeContext.Provider>;
}

export function useBlindMode() {
  return useContext(BlindModeContext);
}