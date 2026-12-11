import { computed, ref } from 'vue';
import { defineStore } from 'pinia';
import {
  cancelDoctorAppointment,
  fetchOfficesByEmergency,
  finishDoctorAppointment,
  finishOfficeReception,
  inviteNextPatient,
  startDoctorAppointment,
  startOfficeReception,
} from '@/services/api';
import { isDoctorRole, useAuthStore } from '@/stores/auth';

export const useDoctorStore = defineStore('doctor', () => {
  const offices = ref([]);
  const currentTicket = ref(null);
  const loading = ref(false);
  const actionLoading = ref(false);
  const activeAction = ref('');
  const error = ref('');
  const actionError = ref('');
  const actionMessage = ref('');
  const roleError = ref('');

  const assignedOffice = computed(() => {
    const authStore = useAuthStore();
    if (authStore.userId === null || authStore.userId === undefined || authStore.userId === '') {
      return null;
    }
    return (
      offices.value.find(
        (office) =>
          office?.doctorId !== null &&
          office?.doctorId !== undefined &&
          String(office.doctorId) === String(authStore.userId),
      ) || null
    );
  });

  function resetState() {
    offices.value = [];
    currentTicket.value = null;
    loading.value = false;
    actionLoading.value = false;
    activeAction.value = '';
    error.value = '';
    actionError.value = '';
    actionMessage.value = '';
    roleError.value = '';
  }

  async function initializeDoctorPanel() {
    const authStore = useAuthStore();
    error.value = '';
    actionError.value = '';
    actionMessage.value = '';
    roleError.value = '';

    if (!authStore.isAuthenticated) {
      return 'unauthenticated';
    }

    loading.value = true;
    try {
      if (authStore.userId === null || authStore.userId === undefined || !authStore.role) {
        await authStore.refreshSessionProfile();
      }

      if (!authStore.isAuthenticated) {
        return 'unauthenticated';
      }

      if (!isDoctorRole(authStore.role)) {
        const currentRoleText = authStore.role ? ` (${authStore.role})` : '';
        roleError.value = `Access is restricted to the Doctor role. Your current account${currentRoleText} does not have permission to open this panel. Please sign in again with a Doctor account.`;
        offices.value = [];
        return 'forbidden';
      }

      if (
        authStore.emergencyId === null ||
        authStore.emergencyId === undefined ||
        authStore.emergencyId === ''
      ) {
        error.value = 'Staff emergency department ID is missing. Please sign in again.';
        offices.value = [];
        return 'error';
      }

      offices.value = await fetchOfficesByEmergency(authStore.emergencyId);
      if (!assignedOffice.value) {
        currentTicket.value = null;
      }
      return 'ready';
    } catch (err) {
      if (err?.isUnauthorized) {
        return 'unauthenticated';
      }
      if (err?.status === 403) {
        roleError.value =
          'Access is restricted to the Doctor role. Please sign in again with a Doctor account.';
        offices.value = [];
        return 'forbidden';
      }
      error.value = err instanceof Error ? err.message : 'Failed to load doctor office data.';
      return 'error';
    } finally {
      loading.value = false;
    }
  }

  async function startReception(officeNumber) {
    const authStore = useAuthStore();
    const trimmed = String(officeNumber ?? '').trim();
    actionError.value = '';
    actionMessage.value = '';

    if (!trimmed) {
      actionError.value = 'Please enter an office number.';
      return 'invalid';
    }

    if (!authStore.isAuthenticated) {
      return 'unauthenticated';
    }

    actionLoading.value = true;
    activeAction.value = 'start-reception';
    try {
      const officeRecord = await startOfficeReception(trimmed);
      if (!officeRecord) {
        throw new Error('Office record was not returned by the server.');
      }

      const normalizedOffice = {
        ...officeRecord,
        doctorId: officeRecord.doctorId ?? authStore.userId,
        number: officeRecord.number ?? trimmed,
      };

      const nextOffices = offices.value.map((office) => {
        const matchesById =
          office?.id !== undefined &&
          office?.id !== null &&
          normalizedOffice.id !== undefined &&
          normalizedOffice.id !== null &&
          String(office.id) === String(normalizedOffice.id);
        const matchesByNumber =
          office?.number !== undefined &&
          office?.number !== null &&
          String(office.number) === String(normalizedOffice.number);

        if (matchesById || matchesByNumber) {
          return normalizedOffice;
        }
        if (
          authStore.userId !== null &&
          authStore.userId !== undefined &&
          office?.doctorId !== null &&
          office?.doctorId !== undefined &&
          String(office.doctorId) === String(authStore.userId)
        ) {
          return { ...office, doctorId: null };
        }
        return office;
      });

      const alreadyPresent = nextOffices.some(
        (office) =>
          (office?.id !== undefined &&
            office?.id !== null &&
            normalizedOffice.id !== undefined &&
            normalizedOffice.id !== null &&
            String(office.id) === String(normalizedOffice.id)) ||
          (office?.number !== undefined &&
            office?.number !== null &&
            String(office.number) === String(normalizedOffice.number)),
      );

      offices.value = alreadyPresent ? nextOffices : [...nextOffices, normalizedOffice];
      return 'ready';
    } catch (err) {
      if (err?.isUnauthorized) {
        return 'unauthenticated';
      }
      if (err?.status === 403) {
        roleError.value =
          'Access is restricted to the Doctor role. Please sign in again with a Doctor account.';
        offices.value = [];
        return 'forbidden';
      }
      actionError.value =
        err instanceof Error ? err.message : 'Failed to start intake in this office.';
      return 'error';
    } finally {
      actionLoading.value = false;
      activeAction.value = '';
    }
  }

  async function finishReception(officeNumber) {
    const authStore = useAuthStore();
    const trimmed = String(officeNumber ?? '').trim();
    actionError.value = '';
    actionMessage.value = '';

    if (!trimmed) {
      actionError.value = 'Office number is required to finish intake.';
      return 'invalid';
    }

    if (!authStore.isAuthenticated) {
      return 'unauthenticated';
    }

    actionLoading.value = true;
    activeAction.value = 'finish-intake';
    try {
      const officeRecord = await finishOfficeReception(trimmed);
      if (!officeRecord) {
        throw new Error('Office record was not returned by the server.');
      }

      const normalizedOffice = {
        ...officeRecord,
        number: officeRecord.number ?? trimmed,
      };

      const nextOffices = offices.value.map((office) => {
        const matchesById =
          office?.id !== undefined &&
          office?.id !== null &&
          normalizedOffice.id !== undefined &&
          normalizedOffice.id !== null &&
          String(office.id) === String(normalizedOffice.id);
        const matchesByNumber =
          office?.number !== undefined &&
          office?.number !== null &&
          String(office.number) === String(normalizedOffice.number);

        return matchesById || matchesByNumber ? normalizedOffice : office;
      });

      const alreadyPresent = nextOffices.some(
        (office) =>
          (office?.id !== undefined &&
            office?.id !== null &&
            normalizedOffice.id !== undefined &&
            normalizedOffice.id !== null &&
            String(office.id) === String(normalizedOffice.id)) ||
          (office?.number !== undefined &&
            office?.number !== null &&
            String(office.number) === String(normalizedOffice.number)),
      );

      offices.value = alreadyPresent ? nextOffices : [...nextOffices, normalizedOffice];
      if (!assignedOffice.value) {
        currentTicket.value = null;
      }
      return 'ready';
    } catch (err) {
      if (err?.isUnauthorized) {
        return 'unauthenticated';
      }
      if (err?.status === 403) {
        roleError.value =
          'Access is restricted to the Doctor role. Please sign in again with a Doctor account.';
        offices.value = [];
        return 'forbidden';
      }
      actionError.value =
        err instanceof Error ? err.message : 'Failed to finish intake in this office.';
      return 'error';
    } finally {
      actionLoading.value = false;
      activeAction.value = '';
    }
  }

  async function inviteNext() {
    const authStore = useAuthStore();
    actionError.value = '';
    actionMessage.value = '';

    if (!authStore.isAuthenticated) {
      return 'unauthenticated';
    }

    actionLoading.value = true;
    activeAction.value = 'call-next';
    try {
      const ticket = await inviteNextPatient();
      if (!ticket) {
        currentTicket.value = null;
        actionMessage.value = 'No patients are currently waiting in the queue.';
        return 'empty';
      }

      currentTicket.value = ticket;
      return 'ready';
    } catch (err) {
      if (err?.isUnauthorized) {
        return 'unauthenticated';
      }
      if (err?.status === 403) {
        roleError.value =
          'Access is restricted to the Doctor role. Please sign in again with a Doctor account.';
        offices.value = [];
        return 'forbidden';
      }
      actionError.value = err instanceof Error ? err.message : 'Failed to invite the next patient.';
      return 'error';
    } finally {
      actionLoading.value = false;
      activeAction.value = '';
    }
  }

  async function startAppointment() {
    const authStore = useAuthStore();
    actionError.value = '';
    actionMessage.value = '';

    if (!authStore.isAuthenticated) {
      return 'unauthenticated';
    }

    actionLoading.value = true;
    activeAction.value = 'start-appointment';
    try {
      const ticket = await startDoctorAppointment();
      if (!ticket) {
        throw new Error('Updated patient ticket was not returned by the server.');
      }

      currentTicket.value = ticket;
      return 'ready';
    } catch (err) {
      if (err?.isUnauthorized) {
        return 'unauthenticated';
      }
      if (err?.status === 403) {
        roleError.value =
          'Access is restricted to the Doctor role. Please sign in again with a Doctor account.';
        offices.value = [];
        return 'forbidden';
      }
      actionError.value =
        err instanceof Error ? err.message : 'Failed to start the patient consultation.';
      return 'error';
    } finally {
      actionLoading.value = false;
      activeAction.value = '';
    }
  }

  async function finishAppointment() {
    const authStore = useAuthStore();
    actionError.value = '';
    actionMessage.value = '';

    if (!authStore.isAuthenticated) {
      return 'unauthenticated';
    }

    actionLoading.value = true;
    activeAction.value = 'finish-appointment';
    try {
      const ticket = await finishDoctorAppointment();
      if (!ticket) {
        throw new Error('System error: updated patient ticket was not returned by the server.');
      }

      if (String(ticket.state ?? '').trim() === 'Finished') {
        currentTicket.value = null;
        return 'ready';
      }

      currentTicket.value = ticket;
      actionError.value =
        'System error: unexpected patient state returned after finishing consultation.';
      return 'error';
    } catch (err) {
      if (err?.isUnauthorized) {
        return 'unauthenticated';
      }
      if (err?.status === 403) {
        roleError.value =
          'Access is restricted to the Doctor role. Please sign in again with a Doctor account.';
        offices.value = [];
        return 'forbidden';
      }
      actionError.value =
        err instanceof Error ? err.message : 'System error: failed to finish consultation.';
      return 'error';
    } finally {
      actionLoading.value = false;
      activeAction.value = '';
    }
  }

  async function cancelInvitedPatient() {
    const authStore = useAuthStore();
    actionError.value = '';
    actionMessage.value = '';

    if (!authStore.isAuthenticated) {
      return 'unauthenticated';
    }

    actionLoading.value = true;
    activeAction.value = 'temp-left-line';
    try {
      const ticket = await cancelDoctorAppointment();
      if (!ticket) {
        throw new Error('System error: updated patient ticket was not returned by the server.');
      }

      if (String(ticket.state ?? '').trim() === 'Canceled') {
        currentTicket.value = null;
        return 'ready';
      }

      currentTicket.value = ticket;
      actionError.value =
        'System error: unexpected patient state returned after canceling patient invitation.';
      return 'error';
    } catch (err) {
      if (err?.isUnauthorized) {
        return 'unauthenticated';
      }
      if (err?.status === 403) {
        roleError.value =
          'Access is restricted to the Doctor role. Please sign in again with a Doctor account.';
        offices.value = [];
        return 'forbidden';
      }
      actionError.value =
        err instanceof Error ? err.message : 'System error: failed to cancel patient invitation.';
      return 'error';
    } finally {
      actionLoading.value = false;
      activeAction.value = '';
    }
  }

  return {
    offices,
    assignedOffice,
    currentTicket,
    loading,
    actionLoading,
    activeAction,
    error,
    actionError,
    actionMessage,
    roleError,
    resetState,
    initializeDoctorPanel,
    startReception,
    finishReception,
    inviteNext,
    startAppointment,
    finishAppointment,
    cancelInvitedPatient,
  };
});
