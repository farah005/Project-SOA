export async function api(user, path, { method = 'GET', body, headers = {} } = {}) {
  const h = { 'Content-Type': 'application/json', ...headers };
  if (user) h.Authorization = 'Basic ' + btoa(`${user.name}:${user.password}`);
  // the three services have their own paths; everything else belongs to platform-api
  const url = /^\/(vols|chambres|comptes)([/?]|$)/.test(path) ? path : '/api/v1' + path;
  let res;
  try {
    // credentials: 'omit' stops the browser showing its own password popup
    res = await fetch(url, { method, headers: h, credentials: 'omit',
      body: body && JSON.stringify(body) });
  } catch {
    throw new Error('The server cannot be reached. Check that the services are running.');
  }
  const data = await res.json().catch(() => null);
  // a failed booking is answered with 409 but still carries the booking
  if (res.ok || typeof data?.status === 'string') return data;
  if (res.status === 401) throw new Error('Wrong user name or password.');
  if (res.status >= 500) throw new Error('A service is unavailable. Try again in a moment.');
  throw new Error(data?.violations?.map(v => v.message).join(', ') || data?.detail || `Request failed (${res.status}).`);
}
