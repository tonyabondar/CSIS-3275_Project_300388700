import { computed, ref } from 'vue';
import { defineStore } from 'pinia';
import {
  createEmergency,
  createOffice,
  createStaffMember,
  deleteEmergency,
  deleteOffice,
  deleteStaffMember,
  fetchEmergencies,
  fetchOffices,
  fetchStaffList,
  updateEmergency,
  updateOffice,
  updateStaffMember,
} from '@/services/api';
import { isAdminPanelRole, isSysAdminRole, useAuthStore } from '@/stores/auth';

export const useAdminStore = defineStore('admin', () => {
  const emergencies = ref([]);
  const offices = ref([]);
  const staff = ref([]);

  const loading = ref(false);
  const saving = ref(false);
  const error = ref('');
  const roleError = ref('');
  const staffError = ref('');
  const actionError = ref('');

  const isSysAdmin = computed(() => {
    const authStore = useAuthStore();
    return isSysAdminRole(authStore.role);
  });

  const canAccessAdminPanel = computed(() => {
    const authStore = useAuthStore();
    return isAdminPanelRole(authStore.role);
  });

  function resetState() {
    emergencies.value = [];
    offices.value = [];
    staff.value = [];
    loading.value = false;
    saving.value = false;
    error.value = '';
    roleError.value = '';
    staffError.value = '';
    actionError.value = '';
  }

  async function ensureAuthorizedSession() {
    const authStore = useAuthStore();
    if (!authStore.isAuthenticated) {
      return 'unauthenticated';
    }
    if (authStore.userId === null || authStore.userId === undefined || !authStore.role) {
      await authStore.refreshSessionProfile();
    }
    if (!authStore.isAuthenticated) {
      return 'unauthenticated';
    }
    if (!isAdminPanelRole(authStore.role)) {
      const currentRoleText = authStore.role ? ` (${authStore.role})` : '';
      roleError.value = `Access is restricted to Administrator or SysAdmin roles. Your current account${currentRoleText} does not have permission to open this panel. Please sign in again.`;
      return 'forbidden';
    }
    return 'authorized';
  }

  async function loadAllData() {
    const authStore = useAuthStore();
    error.value = '';
    roleError.value = '';
    staffError.value = '';
    actionError.value = '';

    loading.value = true;
    try {
      const access = await ensureAuthorizedSession();
      if (access !== 'authorized') {
        return access;
      }

      const loadedEmergencies = await fetchEmergencies();
      emergencies.value = loadedEmergencies;

      const emergencyIds = loadedEmergencies.map((item) => item.id);
      offices.value = await fetchOffices(emergencyIds);

      if (isSysAdminRole(authStore.role)) {
        try {
          staff.value = await fetchStaffList();
        } catch (err) {
          if (err?.isUnauthorized) {
            throw err;
          }
          staffError.value = err instanceof Error ? err.message : 'Failed to load staff records.';
          staff.value = [];
        }
      } else {
        staff.value = [];
      }

      return 'ready';
    } catch (err) {
      if (err?.isUnauthorized) {
        return 'unauthenticated';
      }
      if (err?.status === 403) {
        roleError.value =
          'Access is restricted to Administrator or SysAdmin roles. Please sign in again.';
        return 'forbidden';
      }
      error.value = err instanceof Error ? err.message : 'Failed to load administration data.';
      return 'error';
    } finally {
      loading.value = false;
    }
  }

  async function saveEmergency(emergencyId, payload) {
    actionError.value = '';
    saving.value = true;
    try {
      if (emergencyId !== null && emergencyId !== undefined && emergencyId !== '') {
        const updated = await updateEmergency(emergencyId, payload);
        if (updated) {
          const idx = emergencies.value.findIndex(
            (item) => String(item.id) === String(emergencyId),
          );
          if (idx !== -1) {
            emergencies.value[idx] = updated;
          } else {
            emergencies.value = [...emergencies.value, updated];
          }
        } else {
          emergencies.value = await fetchEmergencies();
        }
      } else {
        const created = await createEmergency(payload);
        if (created) {
          emergencies.value = [...emergencies.value, created];
        } else {
          emergencies.value = await fetchEmergencies();
        }
      }
      return 'ready';
    } catch (err) {
      if (err?.isUnauthorized) {
        return 'unauthenticated';
      }
      actionError.value = err instanceof Error ? err.message : 'Failed to save emergency record.';
      return 'error';
    } finally {
      saving.value = false;
    }
  }

  async function removeEmergency(emergencyId) {
    actionError.value = '';
    saving.value = true;
    try {
      await deleteEmergency(emergencyId);
      emergencies.value = emergencies.value.filter(
        (item) => String(item.id) !== String(emergencyId),
      );
      offices.value = offices.value.filter(
        (office) => String(office.emergencyId) !== String(emergencyId),
      );
      return 'ready';
    } catch (err) {
      if (err?.isUnauthorized) {
        return 'unauthenticated';
      }
      actionError.value =
        err instanceof Error ? err.message : 'Failed to delete emergency department.';
      return 'error';
    } finally {
      saving.value = false;
    }
  }

  async function saveOffice(officeId, payload) {
    actionError.value = '';
    saving.value = true;
    try {
      if (officeId !== null && officeId !== undefined && officeId !== '') {
        const updated = await updateOffice(officeId, payload);
        if (updated) {
          const idx = offices.value.findIndex((item) => String(item.id) === String(officeId));
          if (idx !== -1) {
            offices.value[idx] = updated;
          } else {
            offices.value = [...offices.value, updated];
          }
        } else {
          offices.value = await fetchOffices(emergencies.value.map((item) => item.id));
        }
      } else {
        const created = await createOffice(payload);
        if (created) {
          offices.value = [...offices.value, created];
        } else {
          offices.value = await fetchOffices(emergencies.value.map((item) => item.id));
        }
      }
      return 'ready';
    } catch (err) {
      if (err?.isUnauthorized) {
        return 'unauthenticated';
      }
      actionError.value = err instanceof Error ? err.message : 'Failed to save office record.';
      return 'error';
    } finally {
      saving.value = false;
    }
  }

  async function removeOffice(officeId) {
    actionError.value = '';
    saving.value = true;
    try {
      await deleteOffice(officeId);
      offices.value = offices.value.filter((item) => String(item.id) !== String(officeId));
      return 'ready';
    } catch (err) {
      if (err?.isUnauthorized) {
        return 'unauthenticated';
      }
      actionError.value = err instanceof Error ? err.message : 'Failed to delete office.';
      return 'error';
    } finally {
      saving.value = false;
    }
  }

  async function saveStaff(staffId, payload) {
    const authStore = useAuthStore();
    actionError.value = '';

    if (!isSysAdminRole(authStore.role)) {
      actionError.value = 'Only SysAdmin accounts can manage staff members.';
      return 'forbidden';
    }

    saving.value = true;
    try {
      if (staffId !== null && staffId !== undefined && staffId !== '') {
        const updated = await updateStaffMember(staffId, payload);
        if (updated) {
          const idx = staff.value.findIndex((item) => String(item.id) === String(staffId));
          if (idx !== -1) {
            staff.value[idx] = updated;
          } else {
            staff.value = [...staff.value, updated];
          }
        } else {
          staff.value = await fetchStaffList();
        }
      } else {
        const created = await createStaffMember(payload);
        if (created) {
          staff.value = [...staff.value, created];
        } else {
          staff.value = await fetchStaffList();
        }
      }
      return 'ready';
    } catch (err) {
      if (err?.isUnauthorized) {
        return 'unauthenticated';
      }
      actionError.value = err instanceof Error ? err.message : 'Failed to save staff member.';
      return 'error';
    } finally {
      saving.value = false;
    }
  }

  async function removeStaff(staffId) {
    const authStore = useAuthStore();
    actionError.value = '';

    if (!isSysAdminRole(authStore.role)) {
      actionError.value = 'Only SysAdmin accounts can delete staff members.';
      return 'forbidden';
    }

    saving.value = true;
    try {
      await deleteStaffMember(staffId);
      staff.value = staff.value.filter((item) => String(item.id) !== String(staffId));
      return 'ready';
    } catch (err) {
      if (err?.isUnauthorized) {
        return 'unauthenticated';
      }
      actionError.value = err instanceof Error ? err.message : 'Failed to delete staff member.';
      return 'error';
    } finally {
      saving.value = false;
    }
  }

  return {
    emergencies,
    offices,
    staff,
    loading,
    saving,
    error,
    roleError,
    staffError,
    actionError,
    isSysAdmin,
    canAccessAdminPanel,
    resetState,
    loadAllData,
    saveEmergency,
    removeEmergency,
    saveOffice,
    removeOffice,
    saveStaff,
    removeStaff,
  };
});
