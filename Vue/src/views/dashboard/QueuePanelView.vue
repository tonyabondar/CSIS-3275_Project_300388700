<script setup>
import { computed, onMounted, onUnmounted, watch } from 'vue';
import { storeToRefs } from 'pinia';
import { ArrowLeft, RefreshCw } from 'lucide-vue-next';
import { RouterLink } from 'vue-router';
import PanelTitleCard from '@/components/PanelTitleCard.vue';
import QueueStatusTable from '@/components/QueueStatusTable.vue';
import StateFeedback from '@/components/StateFeedback.vue';
import { useDashboardStore } from '@/stores/dashboard';

const REFRESH_INTERVAL_MS = 30000;

const props = defineProps({
  emergencyId: {
    type: [String, Number],
    required: true,
  },
});

const dashboardStore = useDashboardStore();
const {
  emergencies,
  queueItems,
  queueLoading,
  queueRefreshing,
  queueError,
  queueDate,
  lastUpdatedAt,
} = storeToRefs(dashboardStore);

let refreshTimer = null;

const department = computed(() => dashboardStore.getEmergencyById(props.emergencyId));

const pageTitle = computed(() =>
  department.value ? department.value.name : `Department #${props.emergencyId}`,
);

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
  const parts = [
    `Department ID: ${props.emergencyId}`,
    `Date: ${queueDate.value}`,
    'Auto-refresh: 30s',
  ];
  if (formattedLastUpdated.value) {
    parts.push(`Updated ${formattedLastUpdated.value}`);
  }
  return parts.join(' · ');
});

function startAutoRefresh() {
  stopAutoRefresh();
  refreshTimer = window.setInterval(() => {
    dashboardStore.loadQueue(props.emergencyId, { background: true });
  }, REFRESH_INTERVAL_MS);
}

function stopAutoRefresh() {
  if (refreshTimer !== null) {
    window.clearInterval(refreshTimer);
    refreshTimer = null;
  }
}

function handleManualRefresh() {
  dashboardStore.loadQueue(props.emergencyId, { background: queueItems.value.length > 0 });
}

watch(
  () => props.emergencyId,
  (newId) => {
    dashboardStore.resetQueueState();
    dashboardStore.loadQueue(newId);
    startAutoRefresh();
  },
);

onMounted(() => {
  if (!emergencies.value.length) {
    dashboardStore.loadEmergencies();
  }
  dashboardStore.loadQueue(props.emergencyId);
  startAutoRefresh();
});

onUnmounted(() => {
  stopAutoRefresh();
});
</script>

<template>
  <div class="space-y-6">
    <div>
      <RouterLink
        to="/dashboard"
        class="inline-flex items-center gap-1.5 text-xs font-medium text-slate-600 hover:text-slate-900 transition-colors duration-150 whitespace-nowrap focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-blue-900"
      >
        <ArrowLeft class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
        <span>Back to Departments</span>
      </RouterLink>
    </div>

    <PanelTitleCard :title="pageTitle" :subtitle="headerSubtitle">
      <template #actions>
        <button
          type="button"
          :disabled="queueLoading || queueRefreshing"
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
      </template>
    </PanelTitleCard>

    <StateFeedback v-if="queueLoading && !queueItems.length" state="loading" :rows="6" />

    <StateFeedback
      v-else-if="queueError && !queueItems.length"
      state="error"
      title="Failed to load queue status"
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
        message="There are currently no tickets in the queue for this department today."
        action-label="Refresh"
        @action="handleManualRefresh"
      />

      <QueueStatusTable v-else :items="queueItems" />
    </template>
  </div>
</template>
