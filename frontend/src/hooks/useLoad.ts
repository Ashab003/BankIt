import { useCallback, useEffect, useRef, useState } from 'react';

// Loads data when the page opens, and again whenever something in `dependencies` changes.
// const { data, error, loading, reload } = useLoad(() => getBeneficiaries(), []);
export function useLoad<T>(load: () => Promise<T>, dependencies: unknown[]) {
  const [data, setData] = useState<T | null>(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);

  // counts the calls, so a slow old answer never replaces a newer one
  const callNumber = useRef(0);

  const reload = useCallback(async () => {
    const thisCall = ++callNumber.current;
    setLoading(true);

    try {
      const result = await load();
      if (thisCall !== callNumber.current) return;
      setData(result);
      setError('');
    } catch (problem) {
      if (thisCall !== callNumber.current) return;
      setError((problem as Error).message);
    }
    setLoading(false);
  }, dependencies);

  useEffect(() => {
    reload();
    return () => {
      callNumber.current++; // the page was closed, ignore the answer
    };
  }, [reload]);

  return { data, error, loading, reload };
}
