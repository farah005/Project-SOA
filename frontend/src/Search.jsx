export default function Search({ trip, start }) {
  const day = offset => new Date(Date.now() + offset * 86400000).toISOString().slice(0, 10);
  function submit(e) {
    e.preventDefault();
    const f = Object.fromEntries(new FormData(e.target));
    start({ destination: f.destination.trim(), travelers: Number(f.travelers),
      checkIn: f.checkIn, checkOut: f.checkOut, flight: null, room: null });
  }
  return (
    <form className="filters" onSubmit={submit}>
      <label>Destination<input name="destination" defaultValue={trip.destination} list="cities" required />
        <datalist id="cities"><option value="Paris" /><option value="Istanbul" /><option value="Rome" /><option value="Dubai" /></datalist>
      </label>
      <label>Travelers<input name="travelers" type="number" min="1" max="9" defaultValue={trip.travelers} required /></label>
      <label>Check-in<input name="checkIn" type="date" min={day(1)} defaultValue={trip.checkIn} required
        onChange={e => { e.target.form.checkOut.min = e.target.value; }} /></label>
      <label>Check-out<input name="checkOut" type="date" min={day(2)} defaultValue={trip.checkOut} required
        onInput={e => e.target.setCustomValidity(e.target.value > e.target.form.checkIn.value ? '' : 'Choose a date after check-in')} /></label>
      <button className="primary">Confirm trip</button>
    </form>
  );
}
