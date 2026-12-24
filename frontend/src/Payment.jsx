import { useEffect, useState } from 'react';
import { api } from './api.js';

export default function Payment({ user, trip, update, go }) {
  const [price, setPrice] = useState(null);
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);
  const [paid, setPaid] = useState(false);
  const ready = trip.flight && trip.room;
  const stay = { travelers: Number(trip.travelers), checkIn: trip.checkIn, checkOut: trip.checkOut,
    repas: trip.repas || 'SANS' };

  useEffect(() => {
    setPrice(null);
    if (!ready || paid) return;
    let current = true;
    api(null, '/quotes', { method: 'POST', body: { ...stay, flight: trip.flight, roomId: trip.room.id } })
      .then(p => { if (current) { setPrice(p); setMessage(''); } })
      .catch(e => { if (current) setMessage(e.message); });
    return () => { current = false; };
  }, [trip.flight, trip.room?.id, trip.travelers, trip.checkIn, trip.checkOut, trip.repas]);

  async function pay(e) {
    e.preventDefault();
    setBusy(true); setMessage('');
    try {
      const b = await api(user, '/bookings', { method: 'POST', headers: { 'Idempotency-Key': trip.key },
        body: { ...stay, flight: trip.flight, roomId: trip.room.id, account: trip.account } });
      if (b.status === 'FAILED') {
        update({});   // new key so that you can try again
        setMessage(`Payment failed and nothing was charged: ${b.error}. Check your account number and balance.`);
      } else {
        setPaid(true);
        setMessage(b.status === 'CONFIRMED' ? 'Payment accepted. Your booking is confirmed.'
          : 'Your booking is still being processed. Check My bookings in a minute.');
      }
    } catch (err) { setMessage(err.message); }
    setBusy(false);
  }

  if (paid) return (
    <>
      <p role="status">{message}</p>
      <button className="primary" onClick={() => go('bookings')}>See my bookings</button>
    </>
  );
  if (!ready) return (
    <>
      <h1>Payment</h1>
      <p>Choose a flight and a room first.</p>
      <button onClick={() => go('flights')}>Choose a flight</button>
      <button onClick={() => go('hotels')}>Choose a room</button>
    </>
  );
  const field = key => ({ value: trip[key], required: true, onChange: e => update({ [key]: e.target.value }) });
  return (
    <>
      <h1>Payment</h1>
      <p>{trip.room.name}, meals: {(trip.repas || 'SANS').replaceAll('_', ' ').toLowerCase()}, {trip.travelers} traveler(s)</p>
      <form className="filters" onSubmit={pay}>
        <label>Payment account number<input {...field('account')} /></label>
        <button className="primary" disabled={busy || !price}>{busy ? 'Paying…' : 'Pay now'}</button>
      </form>
      {price && <p>Flight: {price.flightAmount} TND. Hotel: {price.hotelAmount} TND. <b>Total: {price.totalAmount} TND</b></p>}
      <p role="status">{message}</p>
    </>
  );
}
