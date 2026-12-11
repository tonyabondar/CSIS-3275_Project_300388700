import { computed, ref } from 'vue';
import { defineStore } from 'pinia';
import { CURRENT_DATE } from '@/config/settings';
import {
  createTicket,
  fetchEmergencies,
  fetchTicketById,
  fetchTicketQueue,
  getSystemDateTimeString,
  updateTicket,
} from '@/services/api';
import { useAuthStore } from '@/stores/auth';

export const CTAS_LEVELS = [
  { value: 1, label: '1 — Resuscitation' },
  { value: 2, label: '2 — Emergent' },
  { value: 3, label: '3 — Urgent' },
  { value: 4, label: '4 — Less Urgent' },
  { value: 5, label: '5 — Non-Urgent' },
];

export const TICKET_STATES = ['InLine', 'Invited', 'InTheDoctorOffice', 'Finished', 'Cancelled'];

export const useTriageStore = defineStore('triage', () => {
  const emergencies = ref([]);
  const emergenciesLoading = ref(false);
  const emergenciesError = ref('');

  const selectedEmergencyId = ref(null);
  const queueItems = ref([]);
  const queueLoading = ref(false);
  const queueRefreshing = ref(false);
  const queueError = ref('');
  const queueDate = ref(CURRENT_DATE);
  const lastUpdatedAt = ref(null);

  const submitting = ref(false);
  const submitError = ref('');

  const selectedDepartment = computed(() => {
    if (selectedEmergencyId.value === null) {
      return null;
    }
    return (
      emergencies.value.find((item) => String(item.id) === String(selectedEmergencyId.value)) ||
      null
    );
  });

  function setSelectedEmergencyId(id) {
    selectedEmergencyId.value = id;
  }

  async function loadEmergencies() {
    emergenciesLoading.value = true;
    emergenciesError.value = '';
    try {
      const authStore = useAuthStore();
      emergencies.value = await fetchEmergencies();
      if (authStore.emergencyId !== null && authStore.emergencyId !== undefined) {
        selectedEmergencyId.value = authStore.emergencyId;
      } else if (selectedEmergencyId.value === null && emergencies.value.length > 0) {
        selectedEmergencyId.value = emergencies.value[0].id;
      }
    } catch (error) {
      emergenciesError.value =
        error instanceof Error ? error.message : 'Failed to load departments.';
    } finally {
      emergenciesLoading.value = false;
    }
  }

  async function loadQueue(emergencyId = selectedEmergencyId.value, { background = false } = {}) {
    if (emergencyId === null || emergencyId === undefined || emergencyId === '') {
      return;
    }
    const currentDate = CURRENT_DATE;
    queueDate.value = currentDate;

    if (background) {
      queueRefreshing.value = true;
    } else {
      queueLoading.value = true;
    }
    queueError.value = '';

    try {
      const result = await fetchTicketQueue(currentDate, emergencyId);
      queueItems.value = result.items;
      lastUpdatedAt.value = new Date();
    } catch (error) {
      queueError.value = error instanceof Error ? error.message : 'Failed to load queue.';
    } finally {
      queueLoading.value = false;
      queueRefreshing.value = false;
    }
  }

  function generateUniqueTicketNumber() {
    const existing = new Set(
      queueItems.value
        .map((item) => item?.ticketNumber)
        .filter((num) => num !== null && num !== undefined)
        .map((num) => Number(num)),
    );

    let candidate = Math.floor(100000 + Math.random() * 900000);
    let attempts = 0;
    while (existing.has(candidate) && attempts < 100) {
      candidate = Math.floor(100000 + Math.random() * 900000);
      attempts += 1;
    }
    return candidate;
  }

  async function addPatient(formValues) {
    submitting.value = true;
    submitError.value = '';

    try {
      const authStore = useAuthStore();
      const targetEmergencyId = authStore.emergencyId ?? selectedEmergencyId.value;

      if (
        targetEmergencyId === null ||
        targetEmergencyId === undefined ||
        targetEmergencyId === ''
      ) {
        throw new Error('Staff emergency department ID is missing. Please sign in again.');
      }

      if (
        formValues.levelCTAS === '' ||
        formValues.levelCTAS === null ||
        formValues.levelCTAS === undefined
      ) {
        throw new Error('Please select a CTAS level.');
      }

      const systemDateTime = getSystemDateTimeString();

      const payload = {
        appointmentTime: systemDateTime,
        birthDate: formValues.birthDate || null,
        email: formValues.email || '',
        emergencyId: Number(targetEmergencyId),
        finishTime: null,
        healthCard: formValues.healthCard || '',
        levelCTAS: Number(formValues.levelCTAS),
        medicalRecordNumber:
          formValues.medicalRecordNumber !== '' && formValues.medicalRecordNumber !== null
            ? Number(formValues.medicalRecordNumber)
            : null,
        name: formValues.name,
        officeNumber: null,
        phone: formValues.phone || '',
        problemDescription: formValues.problemDescription || '',
        registerTime: systemDateTime,
        state: 'InLine',
        ticketNumber: generateUniqueTicketNumber(),
      };

      const created = await createTicket(payload);
      selectedEmergencyId.value = payload.emergencyId;
      await loadQueue(payload.emergencyId);
      return created;
    } catch (error) {
      submitError.value = error instanceof Error ? error.message : 'Failed to create patient.';
      throw error;
    } finally {
      submitting.value = false;
    }
  }

  function findTicketInStore(ticketId) {
    return queueItems.value.find((item) => String(item.id) === String(ticketId)) || null;
  }

  async function resolveTicket(ticketId) {
    const cached = findTicketInStore(ticketId);
    if (cached) {
      return cached;
    }
    return fetchTicketById(ticketId);
  }

  async function updatePatient(ticket, { levelCTAS, state }) {
    submitting.value = true;
    submitError.value = '';

    try {
      const payload = {
        ...ticket,
        levelCTAS: Number(levelCTAS),
        state,
      };
      const updated = await updateTicket(ticket.id, payload);

      const index = queueItems.value.findIndex((item) => String(item.id) === String(ticket.id));
      if (index !== -1) {
        queueItems.value[index] = updated && typeof updated === 'object' ? updated : payload;
      }

      return updated || payload;
    } catch (error) {
      submitError.value = error instanceof Error ? error.message : 'Failed to update patient.';
      throw error;
    } finally {
      submitting.value = false;
    }
  }

  return {
    emergencies,
    emergenciesLoading,
    emergenciesError,
    selectedEmergencyId,
    selectedDepartment,
    queueItems,
    queueLoading,
    queueRefreshing,
    queueError,
    queueDate,
    lastUpdatedAt,
    submitting,
    submitError,
    setSelectedEmergencyId,
    loadEmergencies,
    loadQueue,
    generateUniqueTicketNumber,
    addPatient,
    findTicketInStore,
    resolveTicket,
    updatePatient,
  };
});
