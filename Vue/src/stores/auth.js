import { ref } from 'vue';
import { defineStore } from 'pinia';
import { authenticateUser, fetchSessionProfile, logoutUser } from '@/services/api';

const STORAGE_KEY = 'queuecare_auth';

function loadStoredAuth() {
  try {
    const raw = sessionStorage.getItem(STORAGE_KEY);
    if (!raw) {
      return {
        isAuthenticated: false,
        userId: null,
        username: '',
        role: '',
        emergencyId: null,
      };
    }
    const parsed = JSON.parse(raw);
    return {
      isAuthenticated: Boolean(parsed.isAuthenticated),
      userId: parsed.userId ?? null,
      username: typeof parsed.username === 'string' ? parsed.username : '',
      role: typeof parsed.role === 'string' ? parsed.role : '',
      emergencyId: parsed.emergencyId ?? null,
    };
  } catch {
    return {
      isAuthenticated: false,
      userId: null,
      username: '',
      role: '',
      emergencyId: null,
    };
  }
}

export function sanitizeRedirectPath(path) {
  if (typeof path !== 'string' || !path.startsWith('/') || path.startsWith('//')) {
    return '/';
  }
  if (path.startsWith('/login')) {
    return '/';
  }
  return path;
}

export function isDoctorRole(role) {
  if (!role) {
    return false;
  }
  const normalized = String(role).trim().toUpperCase();
  return normalized === 'DOCTOR' || normalized === 'ROLE_DOCTOR';
}

export function isSysAdminRole(role) {
  if (!role) {
    return false;
  }
  const normalized = String(role).trim().toUpperCase();
  return (
    normalized === 'SYSADMIN' ||
    normalized === 'ROLE_SYSADMIN' ||
    normalized === 'SYS_ADMIN' ||
    normalized === 'ROLE_SYS_ADMIN' ||
    normalized === 'SYSTEM_ADMIN' ||
    normalized === 'ROLE_SYSTEM_ADMIN' ||
    normalized === 'SYSTEMADMIN'
  );
}

export function isAdminRole(role) {
  if (!role) {
    return false;
  }
  const normalized = String(role).trim().toUpperCase();
  return (
    normalized === 'ADMIN' ||
    normalized === 'ROLE_ADMIN' ||
    normalized === 'ADMINISTRATOR' ||
    normalized === 'ROLE_ADMINISTRATOR' ||
    normalized === 'ADMINISTRATION' ||
    normalized === 'ROLE_ADMINISTRATION'
  );
}

export function isAdminPanelRole(role) {
  return isSysAdminRole(role) || isAdminRole(role);
}

export const useAuthStore = defineStore('auth', () => {
  const initial = loadStoredAuth();
  const isAuthenticated = ref(initial.isAuthenticated);
  const userId = ref(initial.userId);
  const username = ref(initial.username);
  const role = ref(initial.role);
  const emergencyId = ref(initial.emergencyId);
  const returnUrl = ref('/');
  const loading = ref(false);
  const error = ref('');

  function persistAuth() {
    try {
      if (isAuthenticated.value) {
        sessionStorage.setItem(
          STORAGE_KEY,
          JSON.stringify({
            isAuthenticated: true,
            userId: userId.value,
            username: username.value,
            role: role.value,
            emergencyId: emergencyId.value,
          }),
        );
      } else {
        sessionStorage.removeItem(STORAGE_KEY);
      }
    } catch {
      // Ignore sessionStorage access restrictions
    }
  }

  function setAuth({
    userId: nextUserId = null,
    username: nextUsername = '',
    role: nextRole = '',
    emergencyId: nextEmergencyId = null,
  } = {}) {
    isAuthenticated.value = true;
    userId.value = nextUserId ?? null;
    username.value = nextUsername;
    role.value = nextRole || '';
    emergencyId.value = nextEmergencyId ?? null;
    persistAuth();
  }

  function clearAuth() {
    isAuthenticated.value = false;
    userId.value = null;
    username.value = '';
    role.value = '';
    emergencyId.value = null;
    persistAuth();
  }

  function setReturnUrl(path) {
    returnUrl.value = sanitizeRedirectPath(path);
  }

  function consumeReturnUrl(explicitRedirect) {
    const target = sanitizeRedirectPath(explicitRedirect || returnUrl.value);
    returnUrl.value = '/';
    return target;
  }

  async function refreshSessionProfile() {
    const profile = await fetchSessionProfile();
    if (profile) {
      setAuth({
        userId: profile.userId ?? userId.value,
        username: profile.username || username.value,
        role: profile.role || role.value,
        emergencyId: profile.emergencyId ?? emergencyId.value,
      });
    }
    return profile;
  }

  async function login({ username: userInput, password }) {
    loading.value = true;
    error.value = '';
    try {
      const result = await authenticateUser(userInput, password);
      setAuth({
        userId: result.userId ?? null,
        username: result.username || userInput,
        role: result.role || '',
        emergencyId: result.emergencyId ?? null,
      });
      return result;
    } catch (err) {
      error.value = err instanceof Error ? err.message : 'Authentication failed.';
      throw err;
    } finally {
      loading.value = false;
    }
  }

  async function logout() {
    await logoutUser();
    clearAuth();
    error.value = '';
  }

  return {
    isAuthenticated,
    userId,
    username,
    role,
    emergencyId,
    returnUrl,
    loading,
    error,
    setAuth,
    clearAuth,
    setReturnUrl,
    consumeReturnUrl,
    refreshSessionProfile,
    login,
    logout,
  };
});
