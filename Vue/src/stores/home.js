import { ref } from 'vue';
import { defineStore } from 'pinia';
import { fetchEmergencyById, fetchPublicQueueEmergencies } from '@/services/api';
import { estimateWaitTime } from '@/utils/waitTime';

export const useHomeStore = defineStore('home', () => {
  const departments = ref([]);
  const loading = ref(false);
  const error = ref('');

  async function enrichDepartmentMetrics(dept) {
    const queueLength =
      dept.queueLength !== undefined && dept.queueLength !== null ? Number(dept.queueLength) : 0;
    let estimatedMinutes = null;
    let averageMinutes = null;

    try {
      const estimate = await estimateWaitTime(dept.id, queueLength);
      estimatedMinutes = estimate.estimatedMinutes;
      averageMinutes = estimate.averageMinutes;
    } catch (err) {
      if (err?.isUnauthorized) {
        throw err;
      }
    }

    return {
      ...dept,
      queueLength,
      estimatedMinutes,
      averageMinutes,
    };
  }

  async function loadDepartments() {
    loading.value = true;
    error.value = '';
    try {
      const list = await fetchPublicQueueEmergencies();
      const enriched = await Promise.all(list.map((dept) => enrichDepartmentMetrics(dept)));
      departments.value = enriched;
    } catch (err) {
      error.value = err instanceof Error ? err.message : 'Failed to load departments.';
    } finally {
      loading.value = false;
    }
  }

  async function loadDepartmentById(emergencyId) {
    loading.value = true;
    error.value = '';
    try {
      const existing =
        departments.value.find((item) => String(item.id) === String(emergencyId)) || null;

      const [queueResult, detailResult] = await Promise.allSettled([
        fetchPublicQueueEmergencies(),
        fetchEmergencyById(emergencyId, { skipUnauthorizedRedirect: true }),
      ]);

      const queueDept =
        queueResult.status === 'fulfilled' && Array.isArray(queueResult.value)
          ? queueResult.value.find((item) => String(item.id) === String(emergencyId)) || null
          : null;
      const baseDept = queueDept || existing;
      const detailedDept = detailResult.status === 'fulfilled' ? detailResult.value : null;

      if (!baseDept && !detailedDept) {
        if (detailResult.status === 'rejected') {
          throw detailResult.reason;
        }
        throw new Error(`Department #${emergencyId} was not found.`);
      }

      const mergedDept = {
        ...(baseDept || {}),
        ...(detailedDept || {}),
        id: detailedDept?.id ?? baseDept?.id ?? emergencyId,
        name: detailedDept?.name || baseDept?.name || `Department #${emergencyId}`,
        city: detailedDept?.city || baseDept?.city || '',
        address: detailedDept?.address || baseDept?.address || '',
        latitude: detailedDept?.latitude ?? baseDept?.latitude ?? null,
        longitude: detailedDept?.longitude ?? baseDept?.longitude ?? null,
        queueLength: baseDept?.queueLength ?? detailedDept?.queueLength ?? null,
      };

      const enriched = await enrichDepartmentMetrics(mergedDept);
      const index = departments.value.findIndex((item) => String(item.id) === String(emergencyId));
      if (index !== -1) {
        departments.value[index] = enriched;
      } else {
        departments.value = [...departments.value, enriched];
      }
      return enriched;
    } catch (err) {
      error.value = err instanceof Error ? err.message : 'Failed to load department details.';
      return null;
    } finally {
      loading.value = false;
    }
  }

  function getDepartmentById(emergencyId) {
    return departments.value.find((item) => String(item.id) === String(emergencyId)) || null;
  }

  return {
    departments,
    loading,
    error,
    loadDepartments,
    loadDepartmentById,
    getDepartmentById,
  };
});
