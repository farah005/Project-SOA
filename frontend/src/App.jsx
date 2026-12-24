import { useState } from 'react';
import Login from './Login.jsx';
import Search from './Search.jsx';
import Pick from './Pick.jsx';
import Payment from './Payment.jsx';
import Bookings from './Bookings.jsx';
import Manage from './Manage.jsx';
import { services } from './services.js';

const day = offset => new Date(Date.now() + offset * 86400000).toISOString().slice(0, 10);
const newTrip = () => ({ destination: '', flight: null, room: null, travelers: 1, checkIn: day(7), checkOut: day(9),
  account: '', key: crypto.randomUUID() });
const icons = { search: '🏠', flights: '✈️', hotels: '🏨', payment: '💳', bookings: '🧳' };
const pages = { search: 'Home', flights: 'Flights', hotels: 'Hotels', payment: 'Payment',
  bookings: 'My bookings' };

export default function App() {
  const [user, setUser] = useState(null);
  const [page, setPage] = useState('search');
  const [trip, setTrip] = useState(newTrip);
  // any change to the trip needs a new Idempotency-Key
  const update = change => setTrip(t => ({ ...t, ...change, key: crypto.randomUUID() }));

  if (!user) return <Login onLogin={u => { setUser(u); setPage('search'); setTrip(newTrip()); }} />;
  const admin = user.name === 'admin';
  return (
    <>
      <header>
        <div className="top">
          <button className="brand" onClick={() => setPage('search')}>Travel<span>Reservation</span></button>
          <span>Hello, {user.name}</span>
          <button onClick={() => setUser(null)}>Sign out</button>
        </div>
        <nav>
          {Object.entries(pages).map(([id, title]) => (
            <button key={id} aria-pressed={page === id} onClick={() => setPage(id)}>{icons[id]} {title}</button>
          ))}
          {admin && <button aria-pressed={page === 'accounts'} onClick={() => setPage('accounts')}>👤 Accounts</button>}
        </nav>
      </header>
      {page === 'search' && (
        <div className="hero">
          <h1>Your next trip starts here</h1>
          <p>Flight and hotel together, one secure payment.</p>
        </div>
      )}
      <main className={page}>
      {['flights', 'hotels', 'payment'].includes(page) && (
        <p className="summary">{trip.destination && <>{trip.destination}, {trip.checkIn} to {trip.checkOut}. </>}
          1. Flight: <b>{trip.flight || 'not chosen'}</b> → 2. Room: <b>{trip.room ? trip.room.name : 'not chosen'}</b> → 3. Payment</p>
      )}

      {page === 'search' && <Search trip={trip} start={t => { update(t); setPage('flights'); }} />}
      {page === 'flights' && <Pick type="flights" trip={trip} update={update} next={() => setPage(trip.room ? 'payment' : 'hotels')} />}
      {page === 'hotels' && <Pick type="hotels" trip={trip} update={update} next={() => setPage(trip.flight ? 'payment' : 'flights')} />}
      {page === 'payment' && <Payment user={user} trip={trip} update={update} go={setPage} />}
      {page === 'bookings' && <Bookings user={user} />}
      {admin && services[page] && <Manage key={page} service={services[page]} />}
      </main>
      <footer>Travel Reservation, a university SOA project</footer>
    </>
  );
}
