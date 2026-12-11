<script setup>
import { computed, onMounted, onUnmounted, watch } from 'vue';
import { storeToRefs } from 'pinia';
import { Plus, RefreshCw } from 'lucide-vue-next';
import { useRouter } from 'vue-router';
import PanelTitleCard from '@/components/PanelTitleCard.vue';
import QueueStatusTable from '@/components/QueueStatusTable.vue';
import StateFeedback from '@/components/StateFeedback.vue';
import { useAuthStore } from '@/stores/auth';
import { useTriageStore } from '@/stores/triage';

const REFRESH_INTERVAL_MS = 30000;

const router = useRouter();
const authStore = useAuthStore();
const triageStore = useTriageStore();
const { emergencyId: staffEmergencyId } = storeToRefs(authStore);
const {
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
} = storeToRefs(triageStore);

let refreshTimer = null;

const formattedLastUpdated = computed(() => {
  if (!lastUpdatedAt.value) {
    return null;
  }
  return lastUpdatedAt.value.toLocaleTimeString([], {
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  });
});

const headerSubtitle = computed(() => {
  const parts = [];
  if (selectedDepartment.value) {
    parts.push(selectedDepartment.value.name);
  } else if (selectedEmergencyId.value !== null) {
    parts.push(`Department ID: ${selectedEmergencyId.value}`);
  }
  parts.push(`Date: ${queueDate.value}`);
  if (formattedLastUpdated.value) {
    parts.push(`Updated ${formattedLastUpdated.value}`);
  }
  return parts.join(' · ');
});

function startAutoRefresh() {
  stopAutoRefresh();
  refreshTimer = window.setInterval(() => {
    if (selectedEmergencyId.value !== null) {
      triageStore.loadQueue(selectedEmergencyId.value, { background: true });
    }
  }, REFRESH_INTERVAL_MS);
}

function stopAutoRefresh() {
  if (refreshTimer !== null) {
    window.clearInterval(refreshTimer);
    refreshTimer = null;
  }
}

function handleDepartmentChange(event) {
  const nextId = Number(event.target.value);
  triageStore.setSelectedEmergencyId(nextId);
}

function handleManualRefresh() {
  if (selectedEmergencyId.value !== null) {
    triageStore.loadQueue(selectedEmergencyId.value, { background: queueItems.value.length > 0 });
  } else {
    triageStore.loadEmergencies();
  }
}

function openAddPatient() {
  router.push({ name: 'triage-add' });
}

function openEditPatient(patient) {
  if (patient && patient.id !== undefined && patient.id !== null) {
    router.push({
      name: 'triage-edit',
      params: { ticketId: patient.id },
    });
  }
}

watch(selectedEmergencyId, (newId) => {
  if (newId !== null && newId !== undefined && newId !== '') {
    triageStore.loadQueue(newId);
    startAutoRefresh();
  }
});

watch(staffEmergencyId, (newStaffEmergencyId) => {
  if (newStaffEmergencyId !== null && newStaffEmergencyId !== undefined) {
    triageStore.setSelectedEmergencyId(newStaffEmergencyId);
  }
});

onMounted(async () => {
  if (staffEmergencyId.value !== null && staffEmergencyId.value !== undefined) {
    triageStore.setSelectedEmergencyId(staffEmergencyId.value);
  }
  if (!emergencies.value.length) {
    await triageStore.loadEmergencies();
  }
  if (selectedEmergencyId.value !== null) {
    await triageStore.loadQueue(selectedEmergencyId.value);
    startAutoRefresh();
  }
});

onUnmounted(() => {
  stopAutoRefresh();
});
</script>

<template>
  <div class="space-y-6">
    <PanelTitleCard title="Triage Nurse" :subtitle="headerSubtitle">
      <template #actions>
        <div v-if="emergencies.length" class="flex items-center gap-2">
          <label for="triage-department" class="sr-only">Department</label>
          <select
            id="triage-department"
            :value="selectedEmergencyId ?? ''"
            class="h-10 px-3 text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
            @change="handleDepartmentChange"
          >
            <option v-for="dept in emergencies" :key="dept.id" :value="dept.id">
              {{ dept.name }}
            </option>
          </select>
        </div>

        <button
          type="button"
          :disabled="queueLoading || queueRefreshing || emergenciesLoading"
          class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 disabled:opacity-50 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
          @click="handleManualRefresh"
        >
          <RefreshCw
            class="w-3.5 h-3.5 shrink-0"
            :class="{ 'animate-spin': queueLoading || queueRefreshing }"
            :stroke-width="1.75"
          />
          <span>Refresh</span>
        </button>

        <button
          type="button"
          class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-900 bg-slate-900 text-white hover:bg-slate-800 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
          @click="openAddPatient"
        >
          <Plus class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
          <span>Add Patient</span>
        </button>
      </template>
    </PanelTitleCard>

    <StateFeedback
      v-if="emergenciesError && !emergencies.length"
      state="error"
      title="Failed to load departments"
      :message="emergenciesError"
      action-label="Retry"
      @action="triageStore.loadEmergencies()"
    />

    <StateFeedback
      v-else-if="(emergenciesLoading || queueLoading) && !queueItems.length"
      state="loading"
      :rows="6"
    />

    <StateFeedback
      v-else-if="queueError && !queueItems.length"
      state="error"
      title="Failed to load triage queue"
      :message="queueError"
      action-label="Retry"
      @action="handleManualRefresh"
    />

    <template v-else>
      <div
        v-if="queueError"
        class="bg-white border border-red-200 rounded-md px-5 py-3 text-xs text-red-700 flex items-center justify-between gap-4"
        role="alert"
      >
        <span class="truncate">Background refresh failed: {{ queueError }}</span>
        <button
          type="button"
          class="font-medium underline whitespace-nowrap shrink-0 cursor-pointer"
          @click="handleManualRefresh"
        >
          Retry
        </button>
      </div>

      <StateFeedback
        v-if="!queueItems.length"
        state="empty"
        title="Queue is empty"
        message="There are currently no patients in this department queue. Use Add Patient to register an arrival."
        action-label="Refresh"
        @action="handleManualRefresh"
      />

      <QueueStatusTable
        v-else
        :items="queueItems"
        clickable
        show-patient-name
        @select="openEditPatient"
      />
    </template>
  </div>
</template>
