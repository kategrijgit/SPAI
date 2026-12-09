const BASE = import.meta.env.VITE_API_URL || 'http://127.0.0.1:8080';
export function getToken(){ return localStorage.getItem('spai_token'); }
export function setSession(data){ localStorage.setItem('spai_token', data.token); localStorage.setItem('spai_user', JSON.stringify(data.user || {})); }
export function clearSession(){ localStorage.removeItem('spai_token'); localStorage.removeItem('spai_user'); }
export async function api(path, options={}) {
  const token=getToken();
  const response=await fetch(`${BASE}/api${path}`, {
    ...options,
    headers:{'Content-Type':'application/json', ...(token?{Authorization:`Bearer ${token}`}:{ }), ...(options.headers||{})}
  });
  const body=await response.text();
  let data=null; try { data=body?JSON.parse(body):null; } catch { data=body; }
  if(!response.ok) throw new Error(data?.message || data?.error || `Request failed (${response.status})`);
  return data;
}