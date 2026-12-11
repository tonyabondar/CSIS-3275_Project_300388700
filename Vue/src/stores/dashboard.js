import { ref } from 'vue';
import { defineStore } from 'pinia';
import { CURRENT_DATE } from '@/config/settings';
import { fetchDashboardQueue, fetchEmergencies } from '@/services/api';

export const useDashboardStore = defineStore('dashboard', () => {
  const emergencies = ref([]);
  const emergenciesLoading = ref(false);
  const emergenciesError = ref('');

  const queueItems = ref([]);
  const queueSummary = ref(null);
  const queueLoading = ref(false);
  const queueRefreshing = ref(false);
  const queueError = ref('');
  const queueDate = ref(CURRENT_DATE);
  const lastUpdatedAt = ref(null);

  async function loadEmergencies() {
    emergenciesLoading.value = true;
    emergenciesError.value = '';
    try {
      emergencies.value = await fetchEmergencies();
    } catch (error) {
      emergenciesError.value =
        error instanceof Error ? error.message : 'Failed to load departments.';
    } finally {
      emergenciesLoading.value = false;
    }
  }

  async function loadQueue(emergencyId, { background = false } = {}) {
    const currentDate = CURRENT_DATE;
    queueDate.value = currentDate;

    if (background) {
      queueRefreshing.value = true;
    } else {
      queueLoading.value = true;
    }
    queueError.value = '';

    try {
      const result = await fetchDashboardQueue(currentDate, emergencyId);
      queueItems.value = result.items;
      queueSummary.value = result.summary;
      lastUpdatedAt.value = new Date();
    } catch (error) {
      queueError.value = error instanceof Error ? error.message : 'Failed to load queue status.';
    } finally {
      queueLoading.value = false;
      queueRefreshing.value = false;
    }
  }

  function resetQueueState() {
    queueItems.value = [];
    queueSummary.value = null;
    queueError.value = '';
    lastUpdatedAt.value = null;
  }

  function getEmergencyById(id) {
    return emergencies.value.find((item) => String(item.id) === String(id)) || null;
  }

  return {
    emergencies,
    emergenciesLoading,
    emergenciesError,
    queueItems,
    queueSummary,
    queueLoading,
    queueRefreshing,
    queueError,
    queueDate,
    lastUpdatedAt,
    loadEmergencies,
    loadQueue,
    resetQueueState,
    getEmergencyById,
  };
});
