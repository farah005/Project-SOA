import { useEffect, useState } from 'react';
import { api } from './api.js';

// compare city names without accents, capitals or extra spaces (Dubaï = dubai)
const city = s => (s || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').trim().toLowerCase();

// says why no room is listed
function noRoom(rows, trip, stars) {
  const here = rows.filter(r => !trip.destination || city(r.ville) === city(trip.destination));
  if (!rows.length) return 'hotel-service has no rooms. Restart it from the new project folder.';
  if (!here.length) return `No hotel in "${trip.destination}". Cities with hotels: ${[...new Set(rows.map(r => r.ville).filter(Boolean))].join(', ')}. Change the destination on Home.`;
  const max = Math.max(...here.map(r => r.capacite));
  if (trip.travelers > max) return `One room holds at most ${max} travelers. Choose ${max} or fewer on Home.`;
  if (stars && !here.some(r => r.etoiles === stars)) return `No ${stars} ★ hotel here. Click "All hotels".`;
  return 'No room is left for this search.';
}

const views = {
  flights: {
    title: 'Choose a flight', path: '/vols', empty: 'No flights yet. An admin must add one.',
    match: (f, t) => (!t.destination || city(f.destination) === city(t.destination))
      && f.dateDepart === t.checkIn,
    seats: (f, t) => f.siegesDispo >= t.travelers,
    name: f => `${f.heureDepart?.slice(0, 5) || '--:--'}  ${f.origine || 'Departure'} to ${f.destination || '?'}`,
    detail: f => `Flight ${f.numero}${f.dateDepart ? `, leaves ${f.dateDepart}` : ''}. ${f.siegesDispo} seats left.`,
    price: f => `${f.prix} TND`, left: f => f.siegesDispo, id: f => f.numero,
    choice: f => ({ flight: f.numero }), chosen: (t, f) => t.flight === f.numero
  },
  hotels: {
    title: 'Choose a room', path: '/chambres?size=100', empty: 'No rooms yet. An admin must add one.',
    match: (r, t) => (!t.destination || city(r.ville) === city(t.destination))
      && r.capacite >= t.travelers,
    seats: r => r.nombreDispo > 0,
    name: r => `${'★'.repeat(r.etoiles || 0)} ${r.hotel || 'Hotel'}, ${r.ville || '?'}`,
    detail: r => `${r.type} room for ${r.capacite}. ${r.nombreDispo} left.`,
    price: r => `${r.prix} TND a night`, left: r => r.nombreDispo, id: r => r.id,
    choice: r => ({ room: { id: r.id, name: `${r.hotel || 'Hotel'} (${r.type})` } }),
    chosen: (t, r) => t.room?.id === r.id
  }
};

export default function Pick({ type, trip, update, next }) {
  const view = views[type];
  const [rows, setRows] = useState(null);
  const [error, setError] = useState('');
  const [stars, setStars] = useState(0);
  const [meals, setMeals] = useState({});
  useEffect(() => {
    setRows(null); setError('');
    api(null, view.path).then(setRows).catch(e => setError(e.message));
    if (type === 'hotels') api(null, '/chambres/repas').then(setMeals).catch(e => setError(e.message));
  }, [type]);

  const shown = rows?.filter(r => view.match(r, trip) && (type !== 'hotels' || !stars || r.etoiles === stars))
    .sort((a, b) => (a.heureDepart || '').localeCompare(b.heureDepart || '') || a.prix - b.prix);
  const choose = row => { update(view.choice(row)); next(); };   // go to the next service

  return (
    <>
      <h1>{view.title}</h1>
      {type === 'flights' && <p>Departures on {trip.checkIn}, by time.</p>}
      {type === 'hotels' && (
        <div className="filters">
          <div>{[0, 3, 4, 5].map(n => (
            <button key={n} className={stars === n ? 'primary' : ''} onClick={() => setStars(n)}>
              {n ? `${n} ★` : 'All hotels'}</button>
          ))}</div>
          <label>Meals (per traveler, per night)
            <select value={trip.repas || 'SANS'} onChange={e => update({ repas: e.target.value })}>
              {Object.entries(meals).sort((a, b) => a[1] - b[1]).map(([id, price]) => (
                <option key={id} value={id}>{id.replaceAll('_', ' ').toLowerCase()} (+{price} TND)</option>
              ))}
            </select>
          </label>
        </div>
      )}
      <p role="status">{error || (rows === null && 'Loading…')}</p>
      {shown?.length === 0 && <p>{type === 'hotels' ? noRoom(rows, trip, stars)
        : 'No flight matches your trip. Change the destination, date or travelers on Home.'}</p>}
      {shown?.map(row => (
        <article className={`ticket ${type}`} key={view.id(row)}>
          <div><h2>{view.name(row)}</h2><p>{view.detail(row)}</p></div>
          <div className="stub">
            <b>{view.price(row)}</b>
            <button className={view.chosen(trip, row) ? 'primary' : ''} disabled={!view.seats(row, trip)}
              onClick={() => choose(row)}>{view.chosen(trip, row) ? 'Chosen' : 'Choose'}</button>
          </div>
        </article>
      ))}
    </>
  );
}