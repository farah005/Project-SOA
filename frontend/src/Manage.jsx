import { useEffect, useState } from 'react';
import { api } from './api.js';

export default function Manage({ service }) {
  const { title, path, key, fields, plus, minus, amount, query = '' } = service;
  const empty = Object.fromEntries(fields.map(([name]) => [name, '']));
  const [rows, setRows] = useState(null);
  const [form, setForm] = useState(empty);
  const [editing, setEditing] = useState(null);   // key of the row being edited
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);

  const load = async () => setRows(await api(null, path + query));
  async function run(action, done) {
    setBusy(true); setMessage('');
    try { await action(); await load(); setMessage(done || ''); }
    catch (err) { setMessage(err.message); }
    setBusy(false);
  }
  useEffect(() => { run(async () => {}); }, []);

  const reset = () => { setForm(empty); setEditing(null); };
  function save(e) {
    e.preventDefault();
    const body = Object.fromEntries(fields.map(([name, , type]) =>
      [name, form[name] === '' || form[name] === null ? null : type === 'number' ? Number(form[name]) : form[name]]));
    run(async () => {
      await api(null, editing === null ? path : `${path}/${encodeURIComponent(editing)}`,
        { method: editing === null ? 'POST' : 'PUT', body });
      reset();
    }, 'Saved.');
  }
  function change(row, [action, label]) {
    const value = Number(window.prompt(`${label}: how much?`, '1'));
    if (value > 0) run(() => api(null, `${path}/${encodeURIComponent(row[key])}/${action}`,
      { method: 'POST', body: { [amount]: value } }), `${label} done.`);
  }
  function remove(row) {
    if (window.confirm(`Delete ${row[key]}?`))
      run(() => api(null, `${path}/${encodeURIComponent(row[key])}`, { method: 'DELETE' }), 'Deleted.');
  }

  return (
    <>
      <h1>{title}</h1>
      <form className="filters" onSubmit={save}>
        {fields.map(([name, label, type = 'text']) => (
          <label key={name}>{label}
            <input type={type} min={type === 'number' ? 0 : undefined} step={type === 'number' ? 'any' : undefined}
              value={form[name] ?? ''} disabled={editing !== null && name === key}
              required={type === 'number' || name === 'numero' || name === 'type'}
              onChange={e => setForm({ ...form, [name]: e.target.value })} />
          </label>
        ))}
        <button className="primary" disabled={busy}>{editing === null ? 'Add' : 'Save changes'}</button>
        {editing !== null && <button type="button" onClick={reset}>Stop editing</button>}
      </form>
      <p role="status">{busy ? 'Please wait…' : message}</p>
      {rows?.length === 0 && <p>Nothing here yet. Use the form to add the first one.</p>}
      {rows?.length > 0 && (
        <div className="table">
          <table>
            <thead><tr>{fields.map(([name, label]) => <th key={name}>{label}</th>)}<th>Actions</th></tr></thead>
            <tbody>
              {rows.map(row => (
                <tr key={row.id}>
                  {fields.map(([name]) => <td key={name}>{row[name]}</td>)}
                  <td>
                    <button disabled={busy} onClick={() => { setForm({ ...empty, ...row }); setEditing(row[key]); }}>Edit</button>
                    <button disabled={busy} onClick={() => change(row, plus)}>{plus[1]}</button>
                    <button disabled={busy} onClick={() => change(row, minus)}>{minus[1]}</button>
                    <button disabled={busy} onClick={() => remove(row)}>Delete</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
