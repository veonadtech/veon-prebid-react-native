import { useCallback, useRef, useState } from 'react';

type AlertMessage = { title: string; message: string };

export function useQueuedAlerts() {
  const queueRef = useRef<AlertMessage[]>([]);
  const activeRef = useRef<AlertMessage | null>(null);
  const [activeAlert, setActiveAlert] = useState<AlertMessage | null>(null);

  const queueAlert = useCallback((title: string, message: string) => {
    queueRef.current.push({ title, message });
    if (activeRef.current) return;
    const next = queueRef.current.shift() ?? null;
    activeRef.current = next;
    setActiveAlert(next);
  }, []);

  const dismissAlert = useCallback(() => {
    const next = queueRef.current.shift() ?? null;
    activeRef.current = next;
    setActiveAlert(next);
  }, []);

  return { activeAlert, queueAlert, dismissAlert };
}
