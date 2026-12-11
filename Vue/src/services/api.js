import { API_BASE_URL, getSystemDateString } from '@/config/settings';

export { API_BASE_URL, getSystemDateString };

let unauthorizedHandler = null;

export function setApiAuthHandlers({ onUnauthorized }) {
  if (typeof onUnauthorized === 'function') {
    unauthorizedHandler = onUnauthorized;
  }
}

export function getSystemDateTimeString(date = new Date()) {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  const hours = String(date.getHours()).padStart(2, '0');
  const minutes = String(date.getMinutes()).padStart(2, '0');
  const seconds = String(date.getSeconds()).padStart(2, '0');
  return `${year}-${month}-${day}T${hours}:${minutes}:${seconds}`;
}

function extractArray(payload, preferredKeys = ['content', 'data', 'items', 'tickets', 'queue']) {
  if (Array.isArray(payload)) {
    return payload;
  }
  if (payload && typeof payload === 'object') {
    for (const key of preferredKeys) {
      if (Array.isArray(payload[key])) {
        return payload[key];
      }
    }
  }
  return [];
}

function extractEmergencyId(payload) {
  if (!payload || typeof payload !== 'object') {
    return null;
  }

  const direct = payload.emergencyId ?? payload.emergency_id ?? payload.emergency?.id;
  if (direct !== undefined && direct !== null && direct !== '') {
    return direct;
  }

  const nestedSources = [payload.user, payload.staff, payload.employee, payload.data];
  for (const source of nestedSources) {
    if (source && typeof source === 'object') {
      const nested = source.emergencyId ?? source.emergency_id ?? source.emergency?.id;
      if (nested !== undefined && nested !== null && nested !== '') {
        return nested;
      }
    }
  }

  return null;
}

function extractUsername(payload, fallbackUsername) {
  if (payload && typeof payload === 'object') {
    const direct = payload.userName ?? payload.username ?? payload.email ?? payload.name;
    if (typeof direct === 'string' && direct) {
      return direct;
    }
    const nested =
      payload.user?.userName ??
      payload.user?.username ??
      payload.staff?.userName ??
      payload.staff?.username;
    if (typeof nested === 'string' && nested) {
      return nested;
    }
  }
  return fallbackUsername;
}

function extractUserId(payload) {
  if (!payload || typeof payload !== 'object') {
    return null;
  }

  const direct = payload.id ?? payload.userId ?? payload.doctorId ?? payload.employeeId;
  if (direct !== undefined && direct !== null && direct !== '') {
    return direct;
  }

  const nestedSources = [payload.user, payload.staff, payload.employee, payload.data];
  for (const source of nestedSources) {
    if (source && typeof source === 'object') {
      const nested = source.id ?? source.userId ?? source.doctorId ?? source.employeeId;
      if (nested !== undefined && nested !== null && nested !== '') {
        return nested;
      }
    }
  }

  return null;
}

function normalizeRoleValue(raw) {
  if (typeof raw === 'string' && raw.trim()) {
    return raw.trim();
  }
  if (Array.isArray(raw) && raw.length > 0) {
    const first = raw[0];
    if (typeof first === 'string' && first.trim()) {
      return first.trim();
    }
    if (first && typeof first === 'object') {
      const val = first.authority ?? first.role ?? first.name;
      if (typeof val === 'string' && val.trim()) {
        return val.trim();
      }
    }
  }
  return '';
}

function extractRole(payload) {
  if (!payload || typeof payload !== 'object') {
    return '';
  }

  const direct = normalizeRoleValue(
    payload.role ?? payload.userRole ?? payload.roles ?? payload.authorities,
  );
  if (direct) {
    return direct;
  }

  const nestedSources = [payload.user, payload.staff, payload.employee, payload.data];
  for (const source of nestedSources) {
    if (source && typeof source === 'object') {
      const nested = normalizeRoleValue(
        source.role ?? source.userRole ?? source.roles ?? source.authorities,
      );
      if (nested) {
        return nested;
      }
    }
  }

  return '';
}

async function parseErrorDetails(response) {
  try {
    const text = await response.text();
    return text || '';
  } catch {
    return '';
  }
}

async function requestJson(url, options = {}) {
  const headers = {
    Accept: 'application/json',
    ...(options.body ? { 'Content-Type': 'application/json' } : {}),
    ...options.headers,
  };

  const response = await fetch(url, {
    method: options.method || 'GET',
    credentials: 'include',
    headers,
    body: options.body ? JSON.stringify(options.body) : undefined,
  });

  if (response.status === 401 && !options.skipUnauthorizedRedirect) {
    if (typeof unauthorizedHandler === 'function') {
      unauthorizedHandler();
    }
    const error = new Error('Authentication required.');
    error.status = 401;
    error.isUnauthorized = true;
    throw error;
  }

  if (!response.ok) {
    const details = await parseErrorDetails(response);
    const error = new Error(
      details
        ? `Request failed (${response.status}): ${details}`
        : `Request failed with status ${response.status}`,
    );
    error.status = response.status;
    throw error;
  }

  if (response.status === 204) {
    return null;
  }

  const text = await response.text();
  return text ? JSON.parse(text) : null;
}

async function fetchCurrentSessionUser() {
  const endpoints = [`${API_BASE_URL}/api/auth/me`, `${API_BASE_URL}/api/auth/user`];
  for (const endpoint of endpoints) {
    try {
      const response = await fetch(endpoint, {
        method: 'GET',
        credentials: 'include',
        headers: {
          Accept: 'application/json',
        },
      });
      if (response.status === 401) {
        if (typeof unauthorizedHandler === 'function') {
          unauthorizedHandler();
        }
        const error = new Error('Authentication required.');
        error.status = 401;
        error.isUnauthorized = true;
        throw error;
      }
      if (!response.ok) {
        continue;
      }
      const text = await response.text();
      if (text) {
        return JSON.parse(text);
      }
    } catch (error) {
      if (error?.isUnauthorized) {
        throw error;
      }
      // Ignore optional profile lookup failure
    }
  }
  return null;
}

export async function fetchSessionProfile() {
  const profile = await fetchCurrentSessionUser();
  if (!profile) {
    return null;
  }
  return {
    userId: extractUserId(profile),
    username: extractUsername(profile, ''),
    role: extractRole(profile),
    emergencyId: extractEmergencyId(profile),
    payload: profile,
  };
}

export async function authenticateUser(username, password) {
  const endpoints = [`${API_BASE_URL}/api/auth/login`, `${API_BASE_URL}/api/login`];

  for (const endpoint of endpoints) {
    const response = await fetch(endpoint, {
      method: 'POST',
      credentials: 'include',
      headers: {
        Accept: 'application/json',
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ userName: username, password }),
    });

    if (response.status === 404) {
      continue;
    }

    if (response.status === 401 || response.status === 403) {
      throw new Error('Invalid username or password.');
    }

    if (!response.ok) {
      const details = await parseErrorDetails(response);
      throw new Error(details || `Sign in failed (${response.status}).`);
    }

    const text = await response.text();
    let payload = text ? JSON.parse(text) : null;
    let emergencyId = extractEmergencyId(payload);
    let userId = extractUserId(payload);
    let role = extractRole(payload);

    if (emergencyId === null || userId === null || !role) {
      try {
        const profile = await fetchCurrentSessionUser();
        if (profile) {
          if (emergencyId === null) {
            emergencyId = extractEmergencyId(profile);
          }
          if (userId === null) {
            userId = extractUserId(profile);
          }
          if (!role) {
            role = extractRole(profile);
          }
          if (!payload) {
            payload = profile;
          }
        }
      } catch {
        // Ignore optional profile lookup failure right after login
      }
    }

    return {
      userId,
      username: extractUsername(payload, username),
      role,
      emergencyId,
      payload,
    };
  }

  throw new Error('Authentication endpoint was not found.');
}

export async function logoutUser() {
  const endpoints = [`${API_BASE_URL}/api/auth/logout`, `${API_BASE_URL}/api/logout`];
  for (const endpoint of endpoints) {
    try {
      const response = await fetch(endpoint, {
        method: 'POST',
        credentials: 'include',
        headers: {
          Accept: 'application/json',
        },
      });
      if (response.status !== 404) {
        break;
      }
    } catch {
      // Ignore network errors during sign out
    }
  }
}

function normalizeEmergencyRecord(item, index = 0) {
  const id = item.id ?? item.emergencyId ?? index + 1;
  const name = item.name ?? item.title ?? item.departmentName ?? item.label ?? `Department #${id}`;
  const city = item.city ?? item.town ?? '';
  const address = item.address ?? item.streetAddress ?? item.location ?? '';
  const rawLat = item.latitude ?? item.lat ?? item.geoLat ?? null;
  const rawLng = item.longitude ?? item.lng ?? item.lon ?? item.geoLng ?? null;
  const latitude = rawLat !== null && rawLat !== '' ? Number(rawLat) : null;
  const longitude = rawLng !== null && rawLng !== '' ? Number(rawLng) : null;

  return {
    ...item,
    id,
    name,
    city,
    address,
    latitude: Number.isFinite(latitude) ? latitude : null,
    longitude: Number.isFinite(longitude) ? longitude : null,
  };
}

export async function fetchEmergencies(options = {}) {
  const payload = await requestJson(`${API_BASE_URL}/api/emergencies`, options);
  const list = extractArray(payload, ['emergencies', 'content', 'data', 'items']);
  return list.map((item, index) => normalizeEmergencyRecord(item, index));
}

export async function createEmergency(emergencyPayload, options = {}) {
  const payload = await requestJson(`${API_BASE_URL}/api/emergencies`, {
    ...options,
    method: 'POST',
    body: emergencyPayload,
  });
  const record = payload?.emergency ?? payload?.data ?? payload?.item ?? payload;
  return record && typeof record === 'object' && !Array.isArray(record)
    ? normalizeEmergencyRecord(record)
    : null;
}

export async function updateEmergency(emergencyId, emergencyPayload, options = {}) {
  if (emergencyId === null || emergencyId === undefined || emergencyId === '') {
    throw new Error('Department ID is required to update.');
  }
  const url = `${API_BASE_URL}/api/emergencies/${encodeURIComponent(String(emergencyId))}`;
  const payload = await requestJson(url, {
    ...options,
    method: 'PUT',
    body: emergencyPayload,
  });
  const record = payload?.emergency ?? payload?.data ?? payload?.item ?? payload;
  return record && typeof record === 'object' && !Array.isArray(record)
    ? normalizeEmergencyRecord({ ...record, id: record.id ?? emergencyId })
    : null;
}

export async function deleteEmergency(emergencyId, options = {}) {
  if (emergencyId === null || emergencyId === undefined || emergencyId === '') {
    throw new Error('Department ID is required to delete.');
  }
  await requestJson(`${API_BASE_URL}/api/emergencies/${encodeURIComponent(String(emergencyId))}`, {
    ...options,
    method: 'DELETE',
  });
}

function normalizeOfficeRecord(item, index = 0) {
  const id = item.id ?? item.officeId ?? index + 1;
  const number = item.number ?? item.officeNumber ?? '';
  const emergencyId = item.emergencyId ?? item.emergency_id ?? item.emergency?.id ?? null;
  const doctorId = item.doctorId ?? item.doctor_id ?? item.doctor?.id ?? null;

  return {
    ...item,
    id,
    number,
    emergencyId,
    doctorId,
  };
}

export async function fetchOfficesByEmergency(emergencyId, options = {}) {
  if (emergencyId === null || emergencyId === undefined || emergencyId === '') {
    throw new Error('Department ID is required to load offices.');
  }

  const payload = await requestJson(
    `${API_BASE_URL}/api/offices/emergency/${encodeURIComponent(String(emergencyId))}`,
    options,
  );
  return extractArray(payload, ['offices', 'content', 'data', 'items']).map((item, index) =>
    normalizeOfficeRecord(item, index),
  );
}

export async function fetchOffices(emergencyIds = [], options = {}) {
  try {
    const payload = await requestJson(`${API_BASE_URL}/api/offices`, options);
    return extractArray(payload, ['offices', 'content', 'data', 'items']).map((item, index) =>
      normalizeOfficeRecord(item, index),
    );
  } catch (error) {
    if ((error?.status === 404 || error?.status === 405) && Array.isArray(emergencyIds)) {
      const validIds = emergencyIds.filter(
        (id) => id !== null && id !== undefined && String(id).trim() !== '',
      );
      if (!validIds.length) {
        return [];
      }
      const results = await Promise.all(validIds.map((id) => fetchOfficesByEmergency(id, options)));
      const merged = [];
      const seen = new Set();
      for (const group of results) {
        for (const office of group) {
          const key =
            office?.id !== undefined && office?.id !== null
              ? String(office.id)
              : `${office.emergencyId}-${office.number}`;
          if (!seen.has(key)) {
            seen.add(key);
            merged.push(office);
          }
        }
      }
      return merged;
    }
    throw error;
  }
}

export async function createOffice(officePayload, options = {}) {
  const payload = await requestJson(`${API_BASE_URL}/api/offices`, {
    ...options,
    method: 'POST',
    body: officePayload,
  });
  const record = payload?.office ?? payload?.data ?? payload?.item ?? payload;
  return record && typeof record === 'object' && !Array.isArray(record)
    ? normalizeOfficeRecord(record)
    : null;
}

export async function updateOffice(officeId, officePayload, options = {}) {
  if (officeId === null || officeId === undefined || officeId === '') {
    throw new Error('Office ID is required to update.');
  }
  const payload = await requestJson(
    `${API_BASE_URL}/api/offices/${encodeURIComponent(String(officeId))}`,
    {
      ...options,
      method: 'PUT',
      body: officePayload,
    },
  );
  const record = payload?.office ?? payload?.data ?? payload?.item ?? payload;
  return record && typeof record === 'object' && !Array.isArray(record)
    ? normalizeOfficeRecord({ ...record, id: record.id ?? officeId })
    : null;
}

export async function deleteOffice(officeId, options = {}) {
  if (officeId === null || officeId === undefined || officeId === '') {
    throw new Error('Office ID is required to delete.');
  }
  await requestJson(`${API_BASE_URL}/api/offices/${encodeURIComponent(String(officeId))}`, {
    ...options,
    method: 'DELETE',
  });
}

let resolvedStaffBaseUrl = '';
const STAFF_ENDPOINT_BASES = [
  `${API_BASE_URL}/api/staff`,
  `${API_BASE_URL}/api/employees`,
  `${API_BASE_URL}/api/users`,
];

function getStaffBaseCandidates() {
  if (resolvedStaffBaseUrl) {
    return [
      resolvedStaffBaseUrl,
      ...STAFF_ENDPOINT_BASES.filter((base) => base !== resolvedStaffBaseUrl),
    ];
  }
  return STAFF_ENDPOINT_BASES;
}

async function requestStaffEndpoint(suffix, options = {}) {
  let lastError = null;
  for (const base of getStaffBaseCandidates()) {
    try {
      const result = await requestJson(`${base}${suffix}`, options);
      resolvedStaffBaseUrl = base;
      return result;
    } catch (error) {
      lastError = error;
      if (error?.status === 404) {
        continue;
      }
      throw error;
    }
  }
  throw lastError || new Error('Staff API endpoint was not found.');
}

function normalizeStaffRecord(item, index = 0) {
  const id = item.id ?? item.userId ?? item.staffId ?? item.employeeId ?? index + 1;
  const userName = item.userName ?? item.username ?? '';
  const name = item.name ?? item.fullName ?? '';
  const role = extractRole(item);
  const emergencyId = extractEmergencyId(item);

  return {
    ...item,
    id,
    userName,
    name,
    role,
    emergencyId,
  };
}

export async function fetchStaffList(options = {}) {
  const payload = await requestStaffEndpoint('', options);
  const list = extractArray(payload, ['staff', 'employees', 'users', 'content', 'data', 'items']);
  return list.map((item, index) => normalizeStaffRecord(item, index));
}

export async function createStaffMember(staffPayload, options = {}) {
  const payload = await requestStaffEndpoint('', {
    ...options,
    method: 'POST',
    body: staffPayload,
  });
  const record =
    payload?.staff ??
    payload?.employee ??
    payload?.user ??
    payload?.data ??
    payload?.item ??
    payload;
  return record && typeof record === 'object' && !Array.isArray(record)
    ? normalizeStaffRecord(record)
    : null;
}

export async function updateStaffMember(staffId, staffPayload, options = {}) {
  if (staffId === null || staffId === undefined || staffId === '') {
    throw new Error('Staff ID is required to update.');
  }
  const payload = await requestStaffEndpoint(`/${encodeURIComponent(String(staffId))}`, {
    ...options,
    method: 'PUT',
    body: staffPayload,
  });
  const record =
    payload?.staff ??
    payload?.employee ??
    payload?.user ??
    payload?.data ??
    payload?.item ??
    payload;
  return record && typeof record === 'object' && !Array.isArray(record)
    ? normalizeStaffRecord({ ...record, id: record.id ?? staffId })
    : null;
}

export async function deleteStaffMember(staffId, options = {}) {
  if (staffId === null || staffId === undefined || staffId === '') {
    throw new Error('Staff ID is required to delete.');
  }
  await requestStaffEndpoint(`/${encodeURIComponent(String(staffId))}`, {
    ...options,
    method: 'DELETE',
  });
}

export async function startOfficeReception(officeNumber, options = {}) {
  const normalized = String(officeNumber ?? '').trim();
  if (!normalized) {
    throw new Error('Office number is required to start intake.');
  }

  const payload = await requestJson(
    `${API_BASE_URL}/api/offices/start-reception/${encodeURIComponent(normalized)}`,
    {
      ...options,
      method: 'POST',
    },
  );

  const office = payload?.office ?? payload?.data ?? payload?.item ?? payload;
  return office && typeof office === 'object' && !Array.isArray(office) ? office : null;
}

export async function finishOfficeReception(officeNumber, options = {}) {
  const normalized = String(officeNumber ?? '').trim();
  if (!normalized) {
    throw new Error('Office number is required to finish intake.');
  }

  const payload = await requestJson(
    `${API_BASE_URL}/api/offices/finish-reception/${encodeURIComponent(normalized)}`,
    {
      ...options,
      method: 'POST',
    },
  );

  const office = payload?.office ?? payload?.data ?? payload?.item ?? payload;
  return office && typeof office === 'object' && !Array.isArray(office) ? office : null;
}

export async function inviteNextPatient(options = {}) {
  let payload;
  try {
    payload = await requestJson(`${API_BASE_URL}/api/queue/invite-next`, {
      ...options,
      method: 'POST',
    });
  } catch (error) {
    if (error?.status === 404) {
      return null;
    }
    throw error;
  }

  if (!payload) {
    return null;
  }

  const candidate = payload?.ticket ?? payload?.data ?? payload?.item ?? payload;
  if (!candidate || typeof candidate !== 'object' || Array.isArray(candidate)) {
    return null;
  }

  const hasTicketIdentity =
    candidate.id !== undefined ||
    candidate.ticketNumber !== undefined ||
    candidate.name !== undefined ||
    candidate.state !== undefined;

  return hasTicketIdentity ? candidate : null;
}

export async function startDoctorAppointment(options = {}) {
  const payload = await requestJson(`${API_BASE_URL}/api/queue/start-appointment`, {
    ...options,
    method: 'POST',
  });

  if (!payload) {
    return null;
  }

  const candidate = payload?.ticket ?? payload?.data ?? payload?.item ?? payload;
  if (!candidate || typeof candidate !== 'object' || Array.isArray(candidate)) {
    return null;
  }

  const hasTicketIdentity =
    candidate.id !== undefined ||
    candidate.ticketNumber !== undefined ||
    candidate.name !== undefined ||
    candidate.state !== undefined;

  return hasTicketIdentity ? candidate : null;
}

export async function finishDoctorAppointment(options = {}) {
  const payload = await requestJson(`${API_BASE_URL}/api/queue/finish-appointment`, {
    ...options,
    method: 'POST',
  });

  if (!payload) {
    return null;
  }

  const candidate = payload?.ticket ?? payload?.data ?? payload?.item ?? payload;
  if (!candidate || typeof candidate !== 'object' || Array.isArray(candidate)) {
    return null;
  }

  const hasTicketIdentity =
    candidate.id !== undefined ||
    candidate.ticketNumber !== undefined ||
    candidate.name !== undefined ||
    candidate.state !== undefined;

  return hasTicketIdentity ? candidate : null;
}

export async function cancelDoctorAppointment(options = {}) {
  const payload = await requestJson(`${API_BASE_URL}/api/queue/cancel`, {
    ...options,
    method: 'POST',
  });

  if (!payload) {
    return null;
  }

  const candidate = payload?.ticket ?? payload?.data ?? payload?.item ?? payload;
  if (!candidate || typeof candidate !== 'object' || Array.isArray(candidate)) {
    return null;
  }

  const hasTicketIdentity =
    candidate.id !== undefined ||
    candidate.ticketNumber !== undefined ||
    candidate.name !== undefined ||
    candidate.state !== undefined;

  return hasTicketIdentity ? candidate : null;
}

export async function fetchEmergencyById(emergencyId, options = {}) {
  if (emergencyId === null || emergencyId === undefined || emergencyId === '') {
    throw new Error('Department ID is required.');
  }

  try {
    const payload = await requestJson(
      `${API_BASE_URL}/api/emergencies/${encodeURIComponent(String(emergencyId))}`,
      options,
    );
    if (payload && typeof payload === 'object' && !Array.isArray(payload)) {
      return normalizeDepartmentRecord({ ...payload, id: payload.id ?? emergencyId });
    }
  } catch (error) {
    if (error?.isUnauthorized && !options.skipUnauthorizedRedirect) {
      throw error;
    }
  }

  const list = await fetchEmergencies(options);
  return list.find((item) => String(item.id) === String(emergencyId)) || null;
}

function normalizeDepartmentRecord(item, index = 0) {
  const id = item.emergencyId ?? item.id ?? index + 1;
  const name =
    item.emergencyName ??
    item.departmentName ??
    item.name ??
    item.title ??
    item.label ??
    `Department #${id}`;
  const city = item.city ?? item.town ?? '';
  const address = item.address ?? item.streetAddress ?? item.location ?? '';
  const rawLat = item.latitude ?? item.lat ?? item.geoLat ?? null;
  const rawLng = item.longitude ?? item.lng ?? item.lon ?? item.geoLng ?? null;
  const latitude = rawLat !== null && rawLat !== '' ? Number(rawLat) : null;
  const longitude = rawLng !== null && rawLng !== '' ? Number(rawLng) : null;
  const rawQueueLength =
    item.queueLength ??
    item.currentQueueLength ??
    item.waitingCount ??
    item.ticketsCount ??
    item.count ??
    item.length;
  const queueLength =
    rawQueueLength !== undefined && rawQueueLength !== null && rawQueueLength !== ''
      ? Number(rawQueueLength)
      : null;

  return {
    ...item,
    id,
    name,
    city,
    address,
    latitude: Number.isFinite(latitude) ? latitude : null,
    longitude: Number.isFinite(longitude) ? longitude : null,
    queueLength: Number.isFinite(queueLength) ? queueLength : null,
  };
}

export async function fetchPublicQueueEmergencies() {
  const payload = await requestJson(`${API_BASE_URL}/api/queue/emergencies`);
  const list = extractArray(payload, ['emergencies', 'content', 'data', 'items', 'queue']);

  if (!list.length) {
    return [];
  }

  const looksLikeTickets = list.some(
    (item) =>
      item &&
      typeof item === 'object' &&
      ('ticketNumber' in item || 'medicalRecordNumber' in item || 'birthDate' in item),
  );

  if (!looksLikeTickets) {
    return list.map((item, index) => normalizeDepartmentRecord(item, index));
  }

  const grouped = new Map();
  for (const item of list) {
    const emergencyId = item?.emergencyId ?? item?.emergency?.id;
    if (emergencyId === undefined || emergencyId === null || emergencyId === '') {
      continue;
    }
    const key = String(emergencyId);
    if (!grouped.has(key)) {
      const base = item.emergency && typeof item.emergency === 'object' ? item.emergency : item;
      grouped.set(key, {
        ...normalizeDepartmentRecord(
          {
            ...base,
            id: emergencyId,
            emergencyId,
            name:
              item.emergencyName ??
              item.departmentName ??
              item.emergency?.name ??
              `Department #${emergencyId}`,
          },
          grouped.size,
        ),
        queueLength: 0,
      });
    }
    grouped.get(key).queueLength += 1;
  }

  return Array.from(grouped.values());
}

export async function fetchPublicQueueTickets(emergencyId = null) {
  const payload = await requestJson(`${API_BASE_URL}/api/queue/emergencies`, {
    skipUnauthorizedRedirect: true,
  });
  const list = extractArray(payload, ['emergencies', 'content', 'data', 'items', 'queue']);
  const tickets = list.filter(
    (item) =>
      item &&
      typeof item === 'object' &&
      ('ticketNumber' in item || 'medicalRecordNumber' in item || 'queueNumber' in item),
  );

  if (emergencyId === null || emergencyId === undefined || emergencyId === '') {
    return tickets;
  }

  return tickets.filter(
    (item) => String(item.emergencyId ?? item.emergency?.id) === String(emergencyId),
  );
}

export async function patientLogin(ticketNumber) {
  const normalized = String(ticketNumber ?? '').trim();
  if (!normalized) {
    throw new Error('Please enter a ticket number.');
  }

  const endpoint = `${API_BASE_URL}/api/queue/patient-login/${encodeURIComponent(normalized)}`;
  let response = await fetch(endpoint, {
    method: 'POST',
    credentials: 'include',
    headers: {
      Accept: 'application/json',
    },
  });

  if (response.status === 405) {
    response = await fetch(endpoint, {
      method: 'GET',
      credentials: 'include',
      headers: {
        Accept: 'application/json',
      },
    });
  }

  if (response.status === 401 || response.status === 403 || response.status === 404) {
    const details = await parseErrorDetails(response);
    throw new Error(details || 'Ticket number was not found.');
  }

  if (!response.ok) {
    const details = await parseErrorDetails(response);
    throw new Error(details || `Patient sign in failed (${response.status}).`);
  }

  const text = await response.text();
  const payload = text ? JSON.parse(text) : null;

  if (!payload || typeof payload !== 'object') {
    throw new Error('Invalid response returned by patient login.');
  }

  const emergencyId = payload.emergencyId ?? payload.emergency_id ?? null;
  const ticketId = payload.ticketId ?? payload.ticket_id ?? null;
  const resolvedTicketNumber = payload.ticketNumber ?? normalized;

  if (emergencyId === null || ticketId === null) {
    throw new Error('Ticket details are incomplete in the server response.');
  }

  return {
    id: payload.id ?? null,
    emergencyId,
    name: payload.name ?? '',
    userName: payload.userName ?? '',
    role: payload.role ?? '',
    ticketId,
    ticketNumber: resolvedTicketNumber,
    state: payload.state ?? '',
    raw: payload,
  };
}

export async function fetchPatientPosition(options = {}) {
  const payload = await requestJson(`${API_BASE_URL}/api/queue/my-position`, options);
  if (!payload || typeof payload !== 'object') {
    throw new Error('Invalid response returned by queue position lookup.');
  }

  return {
    ticketId: payload.ticketId ?? payload.ticket_id ?? null,
    ticketNumber: payload.ticketNumber ?? payload.ticket_number ?? null,
    emergencyId: payload.emergencyId ?? payload.emergency_id ?? null,
    state: payload.state ?? '',
    officeNumber: payload.officeNumber ?? null,
    queueNumber:
      payload.queueNumber !== undefined && payload.queueNumber !== null
        ? Number(payload.queueNumber)
        : null,
    raw: payload,
  };
}

export async function fetchQueueNumberByTicket(ticketNumber) {
  const normalized = String(ticketNumber ?? '').trim();
  if (!normalized) {
    return null;
  }

  const response = await fetch(
    `${API_BASE_URL}/api/queue/number/${encodeURIComponent(normalized)}`,
    {
      method: 'GET',
      credentials: 'include',
      headers: {
        Accept: 'application/json',
      },
    },
  );

  if (response.status === 404 || response.status === 204) {
    return null;
  }

  if (!response.ok) {
    const details = await parseErrorDetails(response);
    const error = new Error(
      details
        ? `Request failed (${response.status}): ${details}`
        : `Request failed with status ${response.status}`,
    );
    error.status = response.status;
    error.isUnauthorized = response.status === 401;
    throw error;
  }

  const text = await response.text();
  if (!text || text.trim() === '' || text.trim().toLowerCase() === 'null') {
    return null;
  }

  const payload = JSON.parse(text);
  if (payload === null || payload === undefined) {
    return null;
  }

  if (typeof payload === 'number' || typeof payload === 'string') {
    const numericQueue = Number(payload);
    if (!Number.isFinite(numericQueue)) {
      return null;
    }
    return {
      ticketId: null,
      ticketNumber: normalized,
      emergencyId: null,
      state: '',
      officeNumber: null,
      queueNumber: numericQueue,
      raw: payload,
    };
  }

  if (typeof payload !== 'object') {
    return null;
  }

  const rawQueueNumber =
    payload.queueNumber ?? payload.queue_number ?? payload.number ?? payload.position ?? null;
  const parsedQueueNumber =
    rawQueueNumber !== null && rawQueueNumber !== undefined && rawQueueNumber !== ''
      ? Number(rawQueueNumber)
      : null;

  const state = payload.state ?? '';
  const stateLower = String(state).trim().toLowerCase();
  const isCanceled = stateLower === 'canceled' || stateLower === 'cancelled';

  if (!isCanceled && (parsedQueueNumber === null || !Number.isFinite(parsedQueueNumber))) {
    return null;
  }

  return {
    ticketId: payload.ticketId ?? payload.id ?? payload.ticket_id ?? null,
    ticketNumber: payload.ticketNumber ?? payload.ticket_number ?? normalized,
    emergencyId: payload.emergencyId ?? payload.emergency_id ?? null,
    state,
    officeNumber: payload.officeNumber ?? null,
    queueNumber:
      parsedQueueNumber !== null && Number.isFinite(parsedQueueNumber) ? parsedQueueNumber : null,
    raw: payload,
  };
}

async function postQueueAction(endpoint, options = {}) {
  try {
    return await requestJson(endpoint, {
      ...options,
      method: 'POST',
    });
  } catch (error) {
    if (error && error.status === 405) {
      return requestJson(endpoint, {
        ...options,
        method: 'GET',
      });
    }
    throw error;
  }
}

export async function tempLeaveLine(options = {}) {
  return postQueueAction(`${API_BASE_URL}/api/queue/temp-left-line`, options);
}

export async function returnToLine(options = {}) {
  return postQueueAction(`${API_BASE_URL}/api/queue/return-to-line`, options);
}

export async function cancelQueueTicket(options = {}) {
  return postQueueAction(`${API_BASE_URL}/api/queue/cancel`, options);
}

function parseQueueResponse(payload) {
  const items = extractArray(payload, ['tickets', 'queue', 'content', 'data', 'items']);

  const summary =
    payload && !Array.isArray(payload) && typeof payload === 'object'
      ? Object.entries(payload).reduce((acc, [key, value]) => {
          if (
            value !== null &&
            value !== undefined &&
            (typeof value === 'string' || typeof value === 'number' || typeof value === 'boolean')
          ) {
            acc[key] = value;
          }
          return acc;
        }, {})
      : null;

  return {
    items,
    summary,
    raw: payload,
  };
}

export async function fetchDashboardQueue(date, emergencyId, options = {}) {
  const url = new URL(`${API_BASE_URL}/api/queue/dashboard`);
  url.searchParams.set('date', date);
  url.searchParams.set('emergencyId', String(emergencyId));

  const payload = await requestJson(url.toString(), options);
  return parseQueueResponse(payload);
}

export async function fetchTicketQueue(date, emergencyId, options = {}) {
  const url = new URL(`${API_BASE_URL}/api/queue`);
  url.searchParams.set('date', date);
  url.searchParams.set('emergencyId', String(emergencyId));

  const payload = await requestJson(url.toString(), options);
  return parseQueueResponse(payload);
}

export async function fetchTicketById(ticketId, options = {}) {
  return requestJson(
    `${API_BASE_URL}/api/tickets/${encodeURIComponent(String(ticketId))}`,
    options,
  );
}

export async function createTicket(ticketPayload) {
  try {
    return await requestJson(`${API_BASE_URL}/api/queue/`, {
      method: 'POST',
      body: ticketPayload,
    });
  } catch (error) {
    if (error && error.status === 404) {
      return requestJson(`${API_BASE_URL}/api/queue`, {
        method: 'POST',
        body: ticketPayload,
      });
    }
    throw error;
  }
}

export async function updateTicket(ticketId, ticketPayload) {
  const url = `${API_BASE_URL}/api/queue/${encodeURIComponent(String(ticketId))}`;
  try {
    return await requestJson(url, {
      method: 'PUT',
      body: ticketPayload,
    });
  } catch (error) {
    if (error && error.status === 405) {
      return requestJson(url, {
        method: 'PATCH',
        body: ticketPayload,
      });
    }
    throw error;
  }
}

function subtractOneMonth(date) {
  const targetYear = date.getMonth() === 0 ? date.getFullYear() - 1 : date.getFullYear();
  const targetMonth = date.getMonth() === 0 ? 11 : date.getMonth() - 1;
  const daysInTargetMonth = new Date(targetYear, targetMonth + 1, 0).getDate();
  const targetDay = Math.min(date.getDate(), daysInTargetMonth);
  return new Date(targetYear, targetMonth, targetDay);
}

export function getDoctorTimeAverageDateRange(referenceDate = new Date()) {
  const endDateObj = new Date(
    referenceDate.getFullYear(),
    referenceDate.getMonth(),
    referenceDate.getDate() - 1,
  );
  const startDateObj = subtractOneMonth(endDateObj);

  return {
    startDate: getSystemDateString(startDateObj),
    endDate: getSystemDateString(endDateObj),
  };
}

export async function fetchAverageDoctorTime(emergencyId, options = {}) {
  if (emergencyId === null || emergencyId === undefined || emergencyId === '') {
    throw new Error('Department ID is required to fetch average wait time.');
  }

  const defaultRange = getDoctorTimeAverageDateRange();
  const startDate = options.startDate || defaultRange.startDate;
  const endDate = options.endDate || defaultRange.endDate;

  const url = new URL(`${API_BASE_URL}/api/queue/doctor-time/average`);
  url.searchParams.set('emergencyId', String(emergencyId));
  url.searchParams.set('startDate', startDate);
  url.searchParams.set('endDate', endDate);

  const payload = await requestJson(url.toString(), options);
  const averageMinutes = Number(payload?.averageMinutes);

  if (!Number.isFinite(averageMinutes)) {
    throw new Error('Invalid averageMinutes value returned by the server.');
  }

  return {
    emergencyId: payload?.emergencyId ?? emergencyId,
    startDate: payload?.startDate ?? startDate,
    endDate: payload?.endDate ?? endDate,
    averageMinutes,
  };
}

export async function fetchMaxDoctorTime(emergencyId, options = {}) {
  if (emergencyId === null || emergencyId === undefined || emergencyId === '') {
    throw new Error('Department ID is required to fetch maximum wait time.');
  }

  const defaultRange = getDoctorTimeAverageDateRange();
  const startDate = options.startDate || defaultRange.startDate;
  const endDate = options.endDate || defaultRange.endDate;

  const url = new URL(`${API_BASE_URL}/api/queue/doctor-time/max`);
  url.searchParams.set('emergencyId', String(emergencyId));
  url.searchParams.set('startDate', startDate);
  url.searchParams.set('endDate', endDate);

  const payload = await requestJson(url.toString(), options);
  const maxMinutes = Number(payload?.maxMinutes);

  if (!Number.isFinite(maxMinutes)) {
    throw new Error('Invalid maxMinutes value returned by the server.');
  }

  return {
    emergencyId: payload?.emergencyId ?? emergencyId,
    startDate: payload?.startDate ?? startDate,
    endDate: payload?.endDate ?? endDate,
    maxMinutes,
  };
}
