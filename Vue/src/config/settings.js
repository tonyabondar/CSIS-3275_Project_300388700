export function getSystemDateString(now) {
  //const now = new Date();
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

export const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080').replace(
  /\/$/,
  '',
);

//export const CURRENT_DATE = import.meta.env.VITE_CURRENT_DATE || getSystemDateString();
const CUR_DATE = new Date(2026, 10, 23);

export const CURRENT_DATE = getSystemDateString(CUR_DATE);

export const FRONT_BASE_URL = (
  import.meta.env.VITE_FRONT_BASE_URL ||
  (typeof window !== 'undefined' ? window.location.origin : 'http://localhost:3000')
).replace(/\/$/, '');
