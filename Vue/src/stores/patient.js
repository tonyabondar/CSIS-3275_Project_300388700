import { computed, ref } from 'vue';
import { defineStore } from 'pinia';
import { getSystemDateString } from '@/config/settings';
import {
  cancelQueueTicket,
  fetchEmergencies,
  fetchEmergencyById,
  fetchPatientPosition,
  fetchPublicQueueEmergencies,
  fetchPublicQueueTickets,
  fetchQueueNumberByTicket,
  fetchTicketById,
  logoutUser,
  patientLogin,
  returnToLine,
  tempLeaveLine,
} from '@/services/api';
import { estimateMaxWaitTime, estimateWaitTime } from '@/utils/waitTime';

const STORAGE_KEY = 'queuecare_patient_ticket';

function getTodayDateString() {
  return getSystemDateString(new Date());
}

function isCanceledState(state) {
  const normalized = String(state || '')
    .trim()
    .toLowerCase();
  return normalized === 'canceled' || normalized === 'cancelled';
}

function loadStoredPatientTicket() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) {
      return { ticketNumber: null, emergencyId: null, ticketId: null, savedDate: '' };
    }
    const parsed = JSON.parse(raw);
    return {
      ticketNumber: parsed?.ticketNumber ?? null,
      emergencyId: parsed?.emergencyId ?? null,
      ticketId: parsed?.ticketId ?? null,
      savedDate: typeof parsed?.savedDate === 'string' ? parsed.savedDate : '',
    };
  } catch {
    return { ticketNumber: null, emergencyId: null, ticketId: null, savedDate: '' };
  }
}

function saveStoredPatientTicket({ ticketNumber, emergencyId, ticketId, savedDate }) {
  try {
    if (
      ticketNumber !== null &&
      ticketNumber !== undefined &&
      emergencyId !== null &&
      emergencyId !== undefined &&
      ticketId !== null &&
      ticketId !== undefined
    ) {
      localStorage.setItem(
        STORAGE_KEY,
        JSON.stringify({
          ticketNumber,
          emergencyId,
          ticketId,
          savedDate: savedDate || getTodayDateString(),
        }),
      );
    } else {
      localStorage.removeItem(STORAGE_KEY);
    }
  } catch {
    // Ignore localStorage access restrictions
  }
}

export const usePatientStore = defineStore('patient', () => {
  const initial = loadStoredPatientTicket();

  const ticketNumber = ref(initial.ticketNumber);
  const emergencyId = ref(initial.emergencyId);
  const ticketId = ref(initial.ticketId);
  const savedDate = ref(initial.savedDate);
  const ticketState = ref('');
  const queueNumber = ref(null);
  const officeNumber = ref(null);

  const departmentName = ref('');
  const departmentCity = ref('');
  const departmentAddress = ref('');

  const estimatedMinutes = ref(null);
  const averageMinutes = ref(null);
  const maxEstimatedMinutes = ref(null);
  const maxMinutes = ref(null);

  const authLoading = ref(false);
  const authError = ref('');
  const actionLoading = ref(false);
  const loading = ref(false);
  const refreshing = ref(false);
  const error = ref('');
  const isCanceled = ref(false);
  const lastUpdatedAt = ref(null);

  const hasActiveTicket = computed(
    () =>
      ticketNumber.value !== null &&
      ticketNumber.value !== '' &&
      emergencyId.value !== null &&
      emergencyId.value !== '' &&
      ticketId.value !== null &&
      ticketId.value !== '',
  );

  function setStoredTicket({
    ticketNumber: nextTicketNumber,
    emergencyId: nextEmergencyId,
    ticketId: nextTicketId,
    state: nextState = '',
    savedDate: nextSavedDate = getTodayDateString(),
  }) {
    ticketNumber.value = nextTicketNumber;
    emergencyId.value = nextEmergencyId;
    ticketId.value = nextTicketId;
    savedDate.value = nextSavedDate;
    if (nextState) {
      ticketState.value = nextState;
    }
    saveStoredPatientTicket({
      ticketNumber: nextTicketNumber,
      emergencyId: nextEmergencyId,
      ticketId: nextTicketId,
      savedDate: nextSavedDate,
    });
  }

  function clearTicket(promptMessage = '') {
    ticketNumber.value = null;
    emergencyId.value = null;
    ticketId.value = null;
    savedDate.value = '';
    ticketState.value = '';
    queueNumber.value = null;
    officeNumber.value = null;
    departmentName.value = '';
    departmentCity.value = '';
    departmentAddress.value = '';
    estimatedMinutes.value = null;
    averageMinutes.value = null;
    maxEstimatedMinutes.value = null;
    maxMinutes.value = null;
    authError.value = promptMessage;
    error.value = '';
    isCanceled.value = false;
    lastUpdatedAt.value = null;
    saveStoredPatientTicket({
      ticketNumber: null,
      emergencyId: null,
      ticketId: null,
      savedDate: '',
    });
  }

  function resetCanceledState() {
    isCanceled.value = false;
  }

  async function handleCanceledSession() {
    await logoutUser();
    clearTicket();
    isCanceled.value = true;
  }

  async function handleUnauthorized(allowReauth) {
    const today = getTodayDateString();
    if (!allowReauth || !ticketNumber.value || savedDate.value !== today) {
      clearTicket('Please enter your ticket number again.');
      return false;
    }

    try {
      const loginData = await patientLogin(ticketNumber.value);
      if (isCanceledState(loginData.state)) {
        await handleCanceledSession();
        return false;
      }
      setStoredTicket({
        ticketNumber: loginData.ticketNumber,
        emergencyId: loginData.emergencyId,
        ticketId: loginData.ticketId,
        state: loginData.state,
        savedDate: today,
      });
      return true;
    } catch {
      clearTicket('Please enter your ticket number again.');
      return false;
    }
  }

  function computeEffectiveQueueLength(resolvedQueueNumber, resolvedState, queueTickets) {
    if (
      resolvedState === 'Finished' ||
      isCanceledState(resolvedState) ||
      resolvedState === 'InTheDoctorOffice'
    ) {
      return 0;
    }

    const activeTickets = queueTickets.filter(
      (item) => item?.state !== 'Finished' && !isCanceledState(item?.state),
    );

    if (activeTickets.length > 0) {
      if (resolvedQueueNumber !== null && Number.isFinite(Number(resolvedQueueNumber))) {
        const numericQueueNum = Number(resolvedQueueNumber);
        const aheadOrEqual = activeTickets.filter(
          (item) =>
            item?.queueNumber !== null &&
            item?.queueNumber !== undefined &&
            Number(item.queueNumber) <= numericQueueNum,
        );
        if (aheadOrEqual.length > 0) {
          return aheadOrEqual.length;
        }
      }

      const idx = activeTickets.findIndex(
        (item) =>
          String(item?.id) === String(ticketId.value) ||
          String(item?.ticketNumber) === String(ticketNumber.value),
      );
      if (idx !== -1) {
        return idx + 1;
      }
    }

    if (resolvedQueueNumber !== null && Number.isFinite(Number(resolvedQueueNumber))) {
      return Math.max(0, Number(resolvedQueueNumber));
    }

    return 0;
  }

  async function loadPatientStatus({ background = false, allowReauth = true } = {}) {
    if (!hasActiveTicket.value) {
      return;
    }

    if (background) {
      refreshing.value = true;
    } else {
      loading.value = true;
    }
    error.value = '';

    try {
      const targetEmergencyId = emergencyId.value;
      const targetTicketId = ticketId.value;

      const [positionRes, deptRes, publicQueueRes] = await Promise.allSettled([
        fetchPatientPosition({ skipUnauthorizedRedirect: true }),
        fetchEmergencyById(targetEmergencyId, { skipUnauthorizedRedirect: true }),
        fetchPublicQueueTickets(targetEmergencyId),
      ]);

      const positionUnauthorized =
        positionRes.status === 'rejected' && positionRes.reason?.isUnauthorized;
      const deptUnauthorized = deptRes.status === 'rejected' && deptRes.reason?.isUnauthorized;

      let positionData = positionRes.status === 'fulfilled' ? positionRes.value : null;

      if (positionUnauthorized) {
        let fallbackByNumber = null;
        try {
          fallbackByNumber = await fetchQueueNumberByTicket(ticketNumber.value);
        } catch {
          fallbackByNumber = null;
        }

        if (!fallbackByNumber) {
          clearTicket(
            'Ticket session expired or ticket was not found. Please enter your ticket number again.',
          );
          return;
        }

        positionData = fallbackByNumber;
      } else if (deptUnauthorized) {
        const reauthed = await handleUnauthorized(allowReauth);
        if (reauthed) {
          await loadPatientStatus({ background, allowReauth: false });
        }
        return;
      }
      if (positionData) {
        if (isCanceledState(positionData.state)) {
          await handleCanceledSession();
          return;
        }

        queueNumber.value =
          positionData.queueNumber !== null && Number.isFinite(positionData.queueNumber)
            ? positionData.queueNumber
            : null;
        if (positionData.state) {
          ticketState.value = positionData.state;
        }
        officeNumber.value = positionData.officeNumber ?? null;

        const nextTicketNumber = positionData.ticketNumber ?? ticketNumber.value;
        const nextEmergencyId = positionData.emergencyId ?? targetEmergencyId;
        const nextTicketId = positionData.ticketId ?? targetTicketId;
        if (
          String(nextTicketNumber) !== String(ticketNumber.value) ||
          String(nextEmergencyId) !== String(emergencyId.value) ||
          String(nextTicketId) !== String(ticketId.value)
        ) {
          setStoredTicket({
            ticketNumber: nextTicketNumber,
            emergencyId: nextEmergencyId,
            ticketId: nextTicketId,
            state: positionData.state,
            savedDate: savedDate.value || getTodayDateString(),
          });
        }
      }

      const activeEmergencyId = emergencyId.value;

      let resolvedDept = deptRes.status === 'fulfilled' ? deptRes.value : null;
      if (!resolvedDept) {
        try {
          const fallbackList = await fetchPublicQueueEmergencies();
          resolvedDept =
            fallbackList.find((item) => String(item.id) === String(activeEmergencyId)) || null;
        } catch {
          // Ignore fallback failure
        }
      }

      departmentName.value = resolvedDept?.name || `Department #${activeEmergencyId}`;
      departmentCity.value = resolvedDept?.city || '';
      departmentAddress.value = resolvedDept?.address || '';

      let queueTickets = publicQueueRes.status === 'fulfilled' ? publicQueueRes.value : [];
      if (!queueTickets.length) {
        try {
          const emergenciesList = await fetchEmergencies({
            skipUnauthorizedRedirect: true,
          });
          const matchedEmergency =
            emergenciesList.find(
              (item) => String(item.id ?? item.emergencyId) === String(activeEmergencyId),
            ) || null;
          if (matchedEmergency) {
            if (!resolvedDept) {
              departmentName.value = matchedEmergency.name || departmentName.value;
              departmentCity.value = matchedEmergency.city || departmentCity.value;
              departmentAddress.value = matchedEmergency.address || departmentAddress.value;
            }
            if (Array.isArray(matchedEmergency.tickets)) {
              queueTickets = matchedEmergency.tickets;
            } else if (Array.isArray(matchedEmergency.queue)) {
              queueTickets = matchedEmergency.queue;
            }
          }
        } catch (err) {
          if (err?.isUnauthorized) {
            const reauthed = await handleUnauthorized(allowReauth);
            if (reauthed) {
              await loadPatientStatus({ background, allowReauth: false });
            }
            return;
          }
        }
      }

      if (!positionData) {
        let fallbackTicket = null;
        try {
          fallbackTicket = await fetchTicketById(ticketId.value, {
            skipUnauthorizedRedirect: true,
          });
        } catch (err) {
          if (err?.isUnauthorized) {
            const reauthed = await handleUnauthorized(allowReauth);
            if (reauthed) {
              await loadPatientStatus({ background, allowReauth: false });
            }
            return;
          }
          fallbackTicket =
            queueTickets.find(
              (item) =>
                String(item?.id) === String(ticketId.value) ||
                String(item?.ticketNumber) === String(ticketNumber.value),
            ) || null;
        }

        if (fallbackTicket) {
          if (isCanceledState(fallbackTicket.state)) {
            await handleCanceledSession();
            return;
          }
          queueNumber.value =
            fallbackTicket.queueNumber !== undefined && fallbackTicket.queueNumber !== null
              ? Number(fallbackTicket.queueNumber)
              : null;
          if (fallbackTicket.state) {
            ticketState.value = fallbackTicket.state;
          }
          officeNumber.value = fallbackTicket.officeNumber ?? null;
        }
      }

      if (isCanceledState(ticketState.value)) {
        await handleCanceledSession();
        return;
      }

      const effectiveLength = computeEffectiveQueueLength(
        queueNumber.value,
        ticketState.value,
        queueTickets,
      );

      const [avgRes, maxRes] = await Promise.allSettled([
        estimateWaitTime(activeEmergencyId, effectiveLength, {
          skipUnauthorizedRedirect: true,
        }),
        estimateMaxWaitTime(activeEmergencyId, effectiveLength, {
          skipUnauthorizedRedirect: true,
        }),
      ]);

      const waitUnauthorized =
        (avgRes.status === 'rejected' && avgRes.reason?.isUnauthorized) ||
        (maxRes.status === 'rejected' && maxRes.reason?.isUnauthorized);

      if (waitUnauthorized) {
        const reauthed = await handleUnauthorized(allowReauth);
        if (reauthed) {
          await loadPatientStatus({ background, allowReauth: false });
        }
        return;
      }

      if (avgRes.status === 'fulfilled') {
        estimatedMinutes.value = avgRes.value.estimatedMinutes;
        averageMinutes.value = avgRes.value.averageMinutes;
      } else {
        estimatedMinutes.value = null;
        averageMinutes.value = null;
      }

      if (maxRes.status === 'fulfilled') {
        maxEstimatedMinutes.value = maxRes.value.estimatedMinutes;
        maxMinutes.value = maxRes.value.maxMinutes;
      } else {
        maxEstimatedMinutes.value = null;
        maxMinutes.value = null;
      }

      lastUpdatedAt.value = new Date();
    } catch (err) {
      if (err?.isUnauthorized) {
        const reauthed = await handleUnauthorized(allowReauth);
        if (reauthed) {
          await loadPatientStatus({ background, allowReauth: false });
        }
        return;
      }
      error.value = err instanceof Error ? err.message : 'Failed to load patient status.';
    } finally {
      loading.value = false;
      refreshing.value = false;
    }
  }

  async function toggleTempLeaveLine({ allowReauth = true } = {}) {
    actionLoading.value = true;
    error.value = '';
    try {
      const isCurrentlyTempLeft = ticketState.value === 'TempLeftLine';
      const response = isCurrentlyTempLeft
        ? await returnToLine({ skipUnauthorizedRedirect: true })
        : await tempLeaveLine({ skipUnauthorizedRedirect: true });

      if (response && typeof response === 'object') {
        if (response.state) {
          ticketState.value = response.state;
        }
        if (response.officeNumber !== undefined) {
          officeNumber.value = response.officeNumber;
        }
        if (response.queueNumber !== undefined && response.queueNumber !== null) {
          queueNumber.value = Number(response.queueNumber);
        }
      }

      if (isCanceledState(ticketState.value)) {
        await handleCanceledSession();
        return response;
      }

      await loadPatientStatus({ allowReauth: true });
      return response;
    } catch (err) {
      if (err?.isUnauthorized) {
        const reauthed = await handleUnauthorized(allowReauth);
        if (reauthed) {
          return toggleTempLeaveLine({ allowReauth: false });
        }
        return null;
      }
      error.value = err instanceof Error ? err.message : 'Failed to update queue status.';
      throw err;
    } finally {
      actionLoading.value = false;
    }
  }

  async function leaveQueue({ allowReauth = true } = {}) {
    actionLoading.value = true;
    error.value = '';
    try {
      const response = await cancelQueueTicket({ skipUnauthorizedRedirect: true });

      if (response && typeof response === 'object' && response.state) {
        ticketState.value = response.state;
      } else {
        ticketState.value = 'Canceled';
      }

      try {
        await loadPatientStatus({ allowReauth: false });
      } catch {
        // Ignore post-cancel refresh failures before finalizing sign out
      }

      if (!isCanceled.value) {
        await handleCanceledSession();
      }

      return response;
    } catch (err) {
      if (err?.isUnauthorized) {
        const reauthed = await handleUnauthorized(allowReauth);
        if (reauthed) {
          return leaveQueue({ allowReauth: false });
        }
        return null;
      }
      error.value = err instanceof Error ? err.message : 'Failed to leave queue.';
      throw err;
    } finally {
      actionLoading.value = false;
    }
  }

  async function submitTicketNumber(inputNumber) {
    authLoading.value = true;
    authError.value = '';
    isCanceled.value = false;
    try {
      const result = await patientLogin(inputNumber);
      if (isCanceledState(result.state)) {
        await handleCanceledSession();
        return result;
      }
      setStoredTicket({
        ticketNumber: result.ticketNumber,
        emergencyId: result.emergencyId,
        ticketId: result.ticketId,
        state: result.state,
        savedDate: getTodayDateString(),
      });
      await loadPatientStatus({ allowReauth: false });
      return result;
    } catch (err) {
      authError.value = err instanceof Error ? err.message : 'Failed to look up ticket number.';
      throw err;
    } finally {
      authLoading.value = false;
    }
  }

  return {
    ticketNumber,
    emergencyId,
    ticketId,
    savedDate,
    ticketState,
    queueNumber,
    officeNumber,
    departmentName,
    departmentCity,
    departmentAddress,
    estimatedMinutes,
    averageMinutes,
    maxEstimatedMinutes,
    maxMinutes,
    authLoading,
    authError,
    actionLoading,
    loading,
    refreshing,
    error,
    isCanceled,
    lastUpdatedAt,
    hasActiveTicket,
    submitTicketNumber,
    loadPatientStatus,
    toggleTempLeaveLine,
    leaveQueue,
    clearTicket,
    resetCanceledState,
  };
});
