import { useRef } from 'react';

function newKey() {
  const random = crypto.getRandomValues(new Uint32Array(4));
  return Array.from(random, (part) => part.toString(16).padStart(8, '0')).join('');
}

// Gives every payment its own key. If the same payment is sent again, for example after the
// connection was lost, it gets the same key and the backend does not pay twice.
export function useIdempotencyKey() {
  const last = useRef({ details: '', key: '' });

  function keyFor(payment: object) {
    const details = JSON.stringify(payment);
    if (last.current.details !== details) last.current = { details, key: newKey() };
    return last.current.key;
  }

  // call this after a successful payment, so the next one is a new payment even with the same details
  function finish() {
    last.current = { details: '', key: '' };
  }

  return { keyFor, finish };
}
