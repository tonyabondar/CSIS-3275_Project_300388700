<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue';
import { storeToRefs } from 'pinia';
import { Home, LogOut, PauseCircle, PlayCircle, RefreshCw, Ticket, XCircle } from 'lucide-vue-next';
import { RouterLink, useRoute, useRouter } from 'vue-router';
import PanelTitleCard from '@/components/PanelTitleCard.vue';
import StateFeedback from '@/components/StateFeedback.vue';
import { usePatientStore } from '@/stores/patient';

const REFRESH_INTERVAL_MS = 60000;

const route = useRoute();
const router = useRouter();
const patientStore = usePatientStore();
const {
  ticketNumber,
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
  hasActiveTicket,
} = storeToRefs(patientStore);

const ticketInput = ref('');
const closeTabNotice = ref(false);
let refreshTimer = null;

const routeTicketNumber = computed(() => {
  const raw = route.params.ticketNumber;
  return typeof raw === 'string' ? raw.trim() : '';
});

const isTempLeft = computed(() => ticketState.value === 'TempLeftLine');

const formattedAddress = computed(() => {
  if (departmentAddress.value && departmentCity.value) {
    return `${departmentAddress.value}, ${departmentCity.value}`;
  }
  return departmentAddress.value || departmentCity.value || '—';
});

const formattedEstimatedWait = computed(() => {
  if (
    estimatedMinutes.value === null ||
    estimatedMinutes.value === undefined ||
    Number.isNaN(Number(estimatedMinutes.value))
  ) {
    return '—';
  }
  return `${Math.round(Number(estimatedMinutes.value))} min`;
});

const formattedMaxWait = computed(() => {
  if (
    maxEstimatedMinutes.value === null ||
    maxEstimatedMinutes.value === undefined ||
    Number.isNaN(Number(maxEstimatedMinutes.value))
  ) {
    return '—';
  }
  return `${Math.round(Number(maxEstimatedMinutes.value))} min`;
});

const statusColorClass = computed(() => {
  const value = String(ticketState.value || '');
  if (!value) {
    return 'text-slate-900';
  }
  const upper = value.toUpperCase();
  if (/(INTHEDOCTOROFFICE|SERVED|DONE|COMPLETED|ACTIVE|READY|FINISHED)/.test(upper)) {
    return 'text-emerald-700';
  }
  if (/(INVITED|CALL|PROGRESS|SERVING)/.test(upper)) {
    return 'text-blue-900';
  }
  if (/(TEMPLEF|INLINE|WAIT|PENDING|QUEUED)/.test(upper)) {
    return 'text-amber-700';
  }
  if (/(CANCEL|ERROR|EXPIRED|MISSED)/.test(upper)) {
    return 'text-red-700';
  }
  return 'text-slate-900';
});

const statusSubtitle = computed(() => {
  const parts = [`Ticket #${ticketNumber.value}`];
  if (ticketState.value) {
    parts.push(`Status: ${ticketState.value}`);
  }
  if (
    officeNumber.value !== null &&
    officeNumber.value !== undefined &&
    officeNumber.value !== ''
  ) {
    parts.push(`Room ${officeNumber.value}`);
  }
  return parts.join(' · ');
});

function startPolling() {
  stopPolling();
  refreshTimer = window.setInterval(() => {
    if (hasActiveTicket.value && !isCanceled.value) {
      patientStore.loadPatientStatus({ background: true });
    }
  }, REFRESH_INTERVAL_MS);
}

function stopPolling() {
  if (refreshTimer !== null) {
    window.clearInterval(refreshTimer);
    refreshTimer = null;
  }
}

watch([isCanceled, hasActiveTicket], ([canceled, active]) => {
  if (canceled || !active) {
    stopPolling();
  }
});

async function handleTicketSubmit() {
  try {
    await patientStore.submitTicketNumber(ticketInput.value);
    ticketInput.value = '';
    if (!isCanceled.value) {
      startPolling();
    }
  } catch {
    // Error is rendered via patientStore.authError
  }
}

async function handleToggleTempLeave() {
  try {
    await patientStore.toggleTempLeaveLine();
  } catch {
    // Error is rendered via patientStore.error
  }
}

async function handleLeaveQueue() {
  try {
    await patientStore.leaveQueue();
  } catch {
    // Error is rendered via patientStore.error
  }
}

function handleRefresh() {
  patientStore.loadPatientStatus();
}

function handleSwitchTicket() {
  stopPolling();
  ticketInput.value = '';
  patientStore.clearTicket();
  if (routeTicketNumber.value) {
    router.replace({ name: 'visitor-panel' });
  }
}

function handleCloseTab() {
  window.close();
  if (!window.closed) {
    closeTabNotice.value = true;
  }
}

function handleGoHome() {
  patientStore.resetCanceledState();
  router.push('/');
}

async function autoLoginFromRoute(paramTicket) {
  if (!paramTicket) {
    return;
  }
  stopPolling();
  patientStore.clearTicket();
  try {
    await patientStore.submitTicketNumber(paramTicket);
    ticketInput.value = '';
    if (!isCanceled.value) {
      startPolling();
    }
  } catch {
    ticketInput.value = paramTicket;
  }
}

watch(routeTicketNumber, (nextTicket, prevTicket) => {
  if (nextTicket && nextTicket !== prevTicket) {
    autoLoginFromRoute(nextTicket);
  }
});

onMounted(() => {
  closeTabNotice.value = false;
  if (routeTicketNumber.value) {
    autoLoginFromRoute(routeTicketNumber.value);
  } else if (hasActiveTicket.value && !isCanceled.value) {
    patientStore.loadPatientStatus();
    startPolling();
  }
});

onUnmounted(() => {
  stopPolling();
  if (isCanceled.value) {
    patientStore.resetCanceledState();
  }
});
</script>

<template>
  <div v-if="isCanceled" class="space-y-6 max-w-lg mx-auto">
    <PanelTitleCard title="You have left the queue" />

    <section class="bg-white border border-slate-200 rounded-md p-6 md:p-8 space-y-5">
      <div class="space-y-2">
        <p class="text-base font-medium text-slate-900">
          If you did not do this, please contact a nurse.
        </p>
        <p class="text-sm text-slate-600">Thank you for using our service.</p>
      </div>

      <p v-if="closeTabNotice" class="text-xs text-slate-500">
        Your browser prevented closing this tab automatically. You may close it manually or return
        to the home page.
      </p>

      <div class="pt-4 border-t border-slate-200 flex flex-wrap items-center gap-3">
        <button
          type="button"
          class="inline-flex items-center px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
          @click="handleCloseTab"
        >
          Close Tab
        </button>
        <button
          type="button"
          class="inline-flex items-center gap-2 px-5 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-900 bg-slate-900 text-white hover:bg-slate-800 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
          @click="handleGoHome"
        >
          <Home class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
          <span>Go to Home</span>
        </button>
      </div>
    </section>
  </div>

  <div v-else-if="routeTicketNumber && authLoading && !hasActiveTicket" class="space-y-6">
    <PanelTitleCard
      title="Patient Queue Panel"
      :subtitle="`Signing in with ticket #${routeTicketNumber}...`"
    />
    <StateFeedback state="loading" :rows="4" />
  </div>

  <div v-else-if="!hasActiveTicket" class="space-y-6 max-w-md mx-auto">
    <PanelTitleCard
      title="Enter Ticket Number"
      subtitle="Enter your queue ticket number to view your department and wait times."
    />

    <form
      class="bg-white border border-slate-200 rounded-md p-6 md:p-8 space-y-5"
      @submit.prevent="handleTicketSubmit"
    >
      <div class="flex items-center gap-2 text-xs font-medium text-slate-600">
        <Ticket class="w-4 h-4 text-slate-500 shrink-0" :stroke-width="1.75" />
        <span>Patient Queue Lookup</span>
      </div>

      <div
        v-if="authError"
        class="border border-red-200 bg-red-50 rounded-md px-4 py-3 text-xs text-red-700"
        role="alert"
      >
        {{ authError }}
      </div>

      <div>
        <label for="patient-ticket-number" class="block text-xs font-medium text-slate-700 mb-1.5">
          Ticket Number
        </label>
        <input
          id="patient-ticket-number"
          v-model.trim="ticketInput"
          type="text"
          inputmode="numeric"
          autocomplete="off"
          placeholder="e.g. 309112"
          required
          class="w-full h-10 px-3 text-sm font-mono tabular-nums rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
        />
      </div>

      <div class="pt-2 flex items-center justify-between gap-3 border-t border-slate-200">
        <RouterLink
          to="/"
          class="inline-flex items-center px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 transition-colors duration-150 whitespace-nowrap shrink-0"
        >
          Back to Home
        </RouterLink>
        <button
          type="submit"
          :disabled="authLoading"
          class="inline-flex items-center px-5 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-900 bg-slate-900 text-white hover:bg-slate-800 disabled:opacity-50 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
        >
          {{ authLoading ? 'Checking...' : 'View Status' }}
        </button>
      </div>
    </form>
  </div>

  <div v-else class="space-y-6">
    <PanelTitleCard title="Patient Queue Panel" :subtitle="statusSubtitle">
      <template #actions>
        <button
          type="button"
          class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
          @click="handleSwitchTicket"
        >
          <LogOut class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
          <span>Change Ticket</span>
        </button>
      </template>

      <template #toolbar>
        <div class="flex flex-wrap items-center gap-3">
          <button
            type="button"
            :disabled="actionLoading || loading"
            class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer disabled:opacity-50 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
            :class="
              isTempLeft
                ? 'border-slate-900 bg-slate-900 text-white hover:bg-slate-800'
                : 'border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400'
            "
            @click="handleToggleTempLeave"
          >
            <PlayCircle v-if="isTempLeft" class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
            <PauseCircle v-else class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
            <span>{{ isTempLeft ? 'Return To Line' : 'Step Away' }}</span>
          </button>

          <button
            type="button"
            :disabled="actionLoading || loading"
            class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-red-200 bg-white text-red-700 hover:bg-red-50 hover:border-red-300 disabled:opacity-50 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
            @click="handleLeaveQueue"
          >
            <XCircle class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
            <span>Leave Queue</span>
          </button>
        </div>

        <button
          type="button"
          :disabled="loading || refreshing || actionLoading"
          class="ml-auto inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 disabled:opacity-50 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
          @click="handleRefresh"
        >
          <RefreshCw
            class="w-3.5 h-3.5 shrink-0"
            :class="{ 'animate-spin': loading || refreshing }"
            :stroke-width="1.75"
          />
          <span>Refresh</span>
        </button>
      </template>
    </PanelTitleCard>

    <StateFeedback v-if="loading && !departmentName" state="loading" :rows="4" />

    <StateFeedback
      v-else-if="error && !departmentName"
      state="error"
      title="Failed to load patient panel"
      :message="error"
      action-label="Retry"
      @action="handleRefresh"
    />

    <template v-else>
      <div
        v-if="error"
        class="border border-red-200 bg-red-50 rounded-md px-4 py-3 text-xs text-red-700"
        role="alert"
      >
        {{ error }}
      </div>

      <section class="bg-white border border-slate-200 rounded-md p-6 md:p-8">
        <dl class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
          <div>
            <dt class="text-xs text-slate-500">Department Name</dt>
            <dd class="mt-1 text-base font-semibold text-slate-900">
              {{ departmentName || '—' }}
            </dd>
          </div>

          <div>
            <dt class="text-xs text-slate-500">Department Address</dt>
            <dd class="mt-1 text-base text-slate-900">
              {{ formattedAddress }}
            </dd>
          </div>

          <div>
            <dt class="text-xs text-slate-500">Status</dt>
            <dd class="mt-1 text-base font-semibold" :class="statusColorClass">
              {{ ticketState || '—' }}
            </dd>
            <p
              v-if="officeNumber !== null && officeNumber !== undefined && officeNumber !== ''"
              class="mt-1 text-xs text-slate-500 tabular-nums"
            >
              Room {{ officeNumber }}
            </p>
          </div>

          <div>
            <dt class="text-xs text-slate-500">Your Queue Number</dt>
            <dd class="mt-1 font-mono text-3xl font-semibold text-slate-900 tabular-nums">
              {{ queueNumber ?? '—' }}
            </dd>
            <p class="mt-1 text-xs text-slate-500">Updates automatically every minute</p>
          </div>

          <div>
            <dt class="text-xs text-slate-500">Estimated Wait Time</dt>
            <dd class="mt-1 font-mono text-3xl font-semibold text-slate-900 tabular-nums">
              {{ formattedEstimatedWait }}
            </dd>
            <p
              v-if="averageMinutes !== null && averageMinutes !== undefined"
              class="mt-1 text-xs text-slate-500 tabular-nums"
            >
              Avg {{ averageMinutes }} min per patient
            </p>
          </div>

          <div>
            <dt class="text-xs text-slate-500">Maximum Wait Time</dt>
            <dd class="mt-1 font-mono text-3xl font-semibold text-slate-900 tabular-nums">
              {{ formattedMaxWait }}
            </dd>
            <p
              v-if="maxMinutes !== null && maxMinutes !== undefined"
              class="mt-1 text-xs text-slate-500 tabular-nums"
            >
              Max {{ maxMinutes }} min per patient
            </p>
          </div>
        </dl>
      </section>
    </template>
  </div>
</template>
