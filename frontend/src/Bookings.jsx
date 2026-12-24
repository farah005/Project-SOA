import { useEffect, useState } from 'react';
import { api } from './api.js';

export default function Bookings({ user }) {
  const [list, setList] = useState(null);
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);

  async function load() {
    try { setList(await api(user, '/bookings')); }
    catch (err) { setMessage(err.message); }
  }
  useEffect(() => { load(); }, []);

  async function cancel(id) {
    if (!window.confirm('Cancel this booking and refund the payment?')) return;
    setBusy(true); setMessage('');
    try {
      const b = await api(user, `/bookings/${id}/cancellation`, { method: 'POST' });
      setMessage(b.status === 'CANCELLED' ? 'Booking cancelled and refunded.'
        : 'Cancellation is still being processed.');
      await load();
    } catch (err) { setMessage(err.message); }
    setBusy(false);
  }

  return (
    <>
      <p role="status">{message || (list === null && 'Loading…')}</p>
      <button onClick={load}>Refresh</button>
      {list?.length === 0 && <p>No bookings yet. Search for a trip to make one.</p>}
      {list?.map(b => (
        <article className="ticket" key={b.id}>
          <div>
            <h2>Flight {b.flight}</h2>
            <p>{b.checkIn} to {b.checkOut}, {b.travelers} traveler(s)</p>
            <span className={`status ${b.status}`}>{b.status.replaceAll('_', ' ').toLowerCase()}</span>
          </div>
          <div className="stub">
            <b>{b.totalAmount ?? '-'} {b.currency}</b>
            {b.status === 'CONFIRMED' && <button disabled={busy} onClick={() => cancel(b.id)}>Cancel booking</button>}
          </div>
        </article>
      ))}
    </>
  );
}
