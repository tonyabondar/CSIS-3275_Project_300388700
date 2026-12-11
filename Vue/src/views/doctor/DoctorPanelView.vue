<script setup>
import { computed, onMounted, ref } from 'vue';
import { storeToRefs } from 'pinia';
import {
  CheckCircle2,
  DoorOpen,
  Info,
  LogOut,
  PauseCircle,
  PhoneCall,
  PlayCircle,
  RefreshCw,
  X,
} from 'lucide-vue-next';
import { useRouter } from 'vue-router';
import PanelTitleCard from '@/components/PanelTitleCard.vue';
import StateFeedback from '@/components/StateFeedback.vue';
import { useAuthStore } from '@/stores/auth';
import { useDoctorStore } from '@/stores/doctor';

const router = useRouter();
const authStore = useAuthStore();
const doctorStore = useDoctorStore();

const { userId, username, emergencyId, isAuthenticated } = storeToRefs(authStore);
const {
  assignedOffice,
  currentTicket,
  loading,
  actionLoading,
  activeAction,
  error,
  actionError,
  actionMessage,
  roleError,
} = storeToRefs(doctorStore);

const officeNumberInput = ref('');

const ticketState = computed(() => String(currentTicket.value?.state ?? '').trim());
const hasActiveTicket = computed(() => Boolean(currentTicket.value));
const canCallNext = computed(() => !actionLoading.value && !hasActiveTicket.value);
const canStartConsultation = computed(
  () => !actionLoading.value && hasActiveTicket.value && ticketState.value === 'Invited',
);
const canFinishConsultation = computed(
  () => !actionLoading.value && hasActiveTicket.value && ticketState.value === 'InTheDoctorOffice',
);
const canTempLeftLine = computed(
  () => !actionLoading.value && hasActiveTicket.value && ticketState.value === 'Invited',
);
const canFinishIntake = computed(() => !actionLoading.value && !hasActiveTicket.value);

const headerSubtitle = computed(() => {
  const parts = [];
  if (emergencyId.value !== null && emergencyId.value !== undefined && emergencyId.value !== '') {
    parts.push(`Department #${emergencyId.value}`);
  }
  if (username.value) {
    parts.push(`Doctor: ${username.value}`);
  } else if (userId.value !== null && userId.value !== undefined) {
    parts.push(`Doctor ID: ${userId.value}`);
  }
  return parts.join(' · ');
});

async function handleReauthenticate() {
  doctorStore.resetState();
  await authStore.logout();
  authStore.setReturnUrl('/doctor');
  router.push({
    name: 'login',
    query: { redirect: '/doctor' },
  });
}

async function loadPanel() {
  if (!isAuthenticated.value) {
    authStore.setReturnUrl('/doctor');
    router.replace({
      name: 'login',
      query: { redirect: '/doctor' },
    });
    return;
  }
  const status = await doctorStore.initializeDoctorPanel();
  if (status === 'unauthenticated') {
    authStore.setReturnUrl('/doctor');
    router.replace({
      name: 'login',
      query: { redirect: '/doctor' },
    });
  }
}

async function handleTempLeftLine() {
  const status = await doctorStore.cancelInvitedPatient();
  if (status === 'unauthenticated') {
    authStore.setReturnUrl('/doctor');
    router.replace({
      name: 'login',
      query: { redirect: '/doctor' },
    });
  }
}

async function handleCallNextPatient() {
  const status = await doctorStore.inviteNext();
  if (status === 'unauthenticated') {
    authStore.setReturnUrl('/doctor');
    router.replace({
      name: 'login',
      query: { redirect: '/doctor' },
    });
  }
}

function dismissActionMessage() {
  doctorStore.actionMessage = '';
}

async function handleStartConsultation() {
  const status = await doctorStore.startAppointment();
  if (status === 'unauthenticated') {
    authStore.setReturnUrl('/doctor');
    router.replace({
      name: 'login',
      query: { redirect: '/doctor' },
    });
  }
}

async function handleFinishConsultation() {
  const status = await doctorStore.finishAppointment();
  if (status === 'unauthenticated') {
    authStore.setReturnUrl('/doctor');
    router.replace({
      name: 'login',
      query: { redirect: '/doctor' },
    });
  }
}

async function handleStartIntake() {
  const trimmed = String(officeNumberInput.value ?? '').trim();
  if (!trimmed) {
    doctorStore.actionError = 'Please enter an office number.';
    return;
  }

  const status = await doctorStore.startReception(trimmed);
  if (status === 'unauthenticated') {
    authStore.setReturnUrl('/doctor');
    router.replace({
      name: 'login',
      query: { redirect: '/doctor' },
    });
    return;
  }

  if (status === 'ready') {
    officeNumberInput.value = '';
  }
}

async function handleFinishIntake() {
  const officeNumber = assignedOffice.value?.number;
  if (officeNumber === null || officeNumber === undefined || String(officeNumber).trim() === '') {
    doctorStore.actionError = 'Office number is missing.';
    return;
  }

  const status = await doctorStore.finishReception(officeNumber);
  if (status === 'unauthenticated') {
    authStore.setReturnUrl('/doctor');
    router.replace({
      name: 'login',
      query: { redirect: '/doctor' },
    });
  }
}

onMounted(() => {
  loadPanel();
});
</script>

<template>
  <div class="space-y-6">
    <StateFeedback
      v-if="loading && !assignedOffice && !roleError && !error"
      state="loading"
      :rows="4"
    />

    <template v-else-if="roleError">
      <PanelTitleCard title="Doctor Panel" :subtitle="headerSubtitle" />
      <StateFeedback
        state="error"
        title="Doctor role required"
        :message="roleError"
        action-label="Sign In Again"
        @action="handleReauthenticate"
      />
    </template>

    <template v-else-if="error">
      <PanelTitleCard title="Doctor Panel" :subtitle="headerSubtitle">
        <template #actions>
          <button
            type="button"
            class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
            @click="handleReauthenticate"
          >
            <span>Sign In Again</span>
          </button>
        </template>
      </PanelTitleCard>
      <StateFeedback
        state="error"
        title="Failed to load doctor panel"
        :message="error"
        action-label="Retry"
        @action="loadPanel"
      />
    </template>

    <template v-else-if="assignedOffice">
      <PanelTitleCard
        :title="`Patient Intake in Office #${assignedOffice.number}`"
        :subtitle="headerSubtitle"
      >
        <template #actions>
          <button
            type="button"
            :disabled="loading"
            class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 disabled:opacity-50 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
            @click="loadPanel"
          >
            <RefreshCw
              class="w-3.5 h-3.5 shrink-0"
              :class="{ 'animate-spin': loading }"
              :stroke-width="1.75"
            />
            <span>Refresh</span>
          </button>
        </template>

        <template #toolbar>
          <div class="flex flex-wrap items-center gap-3">
            <button
              type="button"
              :disabled="!canCallNext"
              class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-900 bg-slate-900 text-white hover:bg-slate-800 disabled:opacity-50 disabled:cursor-not-allowed transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
              @click="handleCallNextPatient"
            >
              <PhoneCall class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
              <span>{{ activeAction === 'call-next' ? 'Calling...' : 'Call Next Patient' }}</span>
            </button>

            <button
              type="button"
              :disabled="!canStartConsultation"
              class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 disabled:opacity-50 disabled:cursor-not-allowed transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
              @click="handleStartConsultation"
            >
              <PlayCircle class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
              <span>{{
                activeAction === 'start-appointment' ? 'Starting...' : 'Start Consultation'
              }}</span>
            </button>

            <button
              type="button"
              :disabled="!canFinishConsultation"
              class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 disabled:opacity-50 disabled:cursor-not-allowed transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
              @click="handleFinishConsultation"
            >
              <CheckCircle2 class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
              <span>{{
                activeAction === 'finish-appointment' ? 'Finishing...' : 'Finish Consultation'
              }}</span>
            </button>

            <button
              type="button"
              :disabled="!canTempLeftLine"
              class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 disabled:opacity-50 disabled:cursor-not-allowed transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
              @click="handleTempLeftLine"
            >
              <PauseCircle class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
              <span>{{
                activeAction === 'temp-left-line'
                  ? 'Updating...'
                  : 'Patient Stepped Away (Temp. Left Line)'
              }}</span>
            </button>

            <button
              type="button"
              :disabled="!canFinishIntake"
              class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 disabled:opacity-50 disabled:cursor-not-allowed transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
              @click="handleFinishIntake"
            >
              <LogOut class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
              <span>{{ activeAction === 'finish-intake' ? 'Finishing...' : 'Finish Intake' }}</span>
            </button>
          </div>
        </template>
      </PanelTitleCard>

      <div
        v-if="actionError"
        role="alert"
        class="border border-red-200 bg-red-50 rounded-md p-4 text-xs text-red-800"
      >
        {{ actionError }}
      </div>

      <section class="bg-white border border-slate-200 rounded-md p-6 md:p-8 space-y-5">
        <div
          class="flex flex-wrap items-center justify-between gap-2 pb-4 border-b border-slate-200"
        >
          <h2 class="text-base font-semibold text-slate-900">Patient Ticket Information</h2>
          <span v-if="!currentTicket" class="text-xs text-slate-500">
            No active patient ticket assigned
          </span>
        </div>

        <dl class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
          <div>
            <dt class="text-xs text-slate-500">Ticket Number</dt>
            <dd class="mt-1 font-mono text-lg font-semibold text-slate-900 tabular-nums">
              {{ currentTicket?.ticketNumber ?? '—' }}
            </dd>
          </div>

          <div>
            <dt class="text-xs text-slate-500">Queue Number</dt>
            <dd class="mt-1 font-mono text-lg font-semibold text-slate-900 tabular-nums">
              {{ currentTicket?.queueNumber ?? '—' }}
            </dd>
          </div>

          <div>
            <dt class="text-xs text-slate-500">State</dt>
            <dd class="mt-1 text-base font-medium text-slate-900">
              {{ currentTicket?.state || '—' }}
            </dd>
          </div>

          <div>
            <dt class="text-xs text-slate-500">Patient Name</dt>
            <dd class="mt-1 text-base font-medium text-slate-900">
              {{ currentTicket?.name || '—' }}
            </dd>
          </div>

          <div>
            <dt class="text-xs text-slate-500">Level CTAS</dt>
            <dd class="mt-1 font-mono text-base text-slate-900 tabular-nums">
              {{ currentTicket?.levelCTAS ?? '—' }}
            </dd>
          </div>

          <div>
            <dt class="text-xs text-slate-500">Birth Date</dt>
            <dd class="mt-1 font-mono text-base text-slate-900 tabular-nums">
              {{ currentTicket?.birthDate || '—' }}
            </dd>
          </div>

          <div>
            <dt class="text-xs text-slate-500">Health Card</dt>
            <dd class="mt-1 font-mono text-sm text-slate-900">
              {{ currentTicket?.healthCard || '—' }}
            </dd>
          </div>

          <div>
            <dt class="text-xs text-slate-500">Medical Record Number</dt>
            <dd class="mt-1 font-mono text-sm text-slate-900 tabular-nums">
              {{ currentTicket?.medicalRecordNumber ?? '—' }}
            </dd>
          </div>

          <div>
            <dt class="text-xs text-slate-500">Phone</dt>
            <dd class="mt-1 font-mono text-sm text-slate-900 tabular-nums">
              {{ currentTicket?.phone || '—' }}
            </dd>
          </div>

          <div>
            <dt class="text-xs text-slate-500">Email</dt>
            <dd class="mt-1 text-sm text-slate-900">
              {{ currentTicket?.email || '—' }}
            </dd>
          </div>

          <div>
            <dt class="text-xs text-slate-500">Register Time</dt>
            <dd class="mt-1 font-mono text-sm text-slate-900 tabular-nums">
              {{ currentTicket?.registerTime || '—' }}
            </dd>
          </div>

          <div>
            <dt class="text-xs text-slate-500">Invitation Time</dt>
            <dd class="mt-1 font-mono text-sm text-slate-900 tabular-nums">
              {{
                currentTicket?.invitaionToOfficeTime || currentTicket?.invitationToOfficeTime || '—'
              }}
            </dd>
          </div>

          <div>
            <dt class="text-xs text-slate-500">Appointment Start</dt>
            <dd class="mt-1 font-mono text-sm text-slate-900 tabular-nums">
              {{ currentTicket?.appointStartTime || '—' }}
            </dd>
          </div>

          <div class="sm:col-span-2 lg:col-span-3">
            <dt class="text-xs text-slate-500">Problem Description</dt>
            <dd class="mt-1 text-sm text-slate-900">
              {{ currentTicket?.problemDescription || '—' }}
            </dd>
          </div>
        </dl>
      </section>
    </template>

    <template v-else>
      <PanelTitleCard title="Start Patient Intake" :subtitle="headerSubtitle">
        <template #actions>
          <button
            type="button"
            :disabled="loading"
            class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 disabled:opacity-50 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
            @click="loadPanel"
          >
            <RefreshCw
              class="w-3.5 h-3.5 shrink-0"
              :class="{ 'animate-spin': loading }"
              :stroke-width="1.75"
            />
            <span>Refresh</span>
          </button>
        </template>
      </PanelTitleCard>

      <form
        novalidate
        class="bg-white border border-slate-200 rounded-md p-6 md:p-8 max-w-md space-y-5"
        @submit.prevent="handleStartIntake"
      >
        <div class="flex items-center gap-2 text-xs font-medium text-slate-600">
          <DoorOpen class="w-4 h-4 text-slate-500 shrink-0" :stroke-width="1.75" />
          <span>Assign consultation office</span>
        </div>

        <div
          v-if="actionError"
          role="alert"
          class="border border-red-200 bg-red-50 rounded-md p-3 text-xs text-red-800"
        >
          {{ actionError }}
        </div>

        <div>
          <label for="doctor-office-number" class="block text-xs font-medium text-slate-700 mb-1.5">
            Office Number
          </label>
          <input
            id="doctor-office-number"
            v-model.trim="officeNumberInput"
            type="text"
            inputmode="numeric"
            autocomplete="off"
            placeholder="e.g. 101"
            :disabled="actionLoading"
            class="w-full h-10 px-3 text-sm font-mono tabular-nums rounded-md border border-slate-300 bg-white text-slate-900 disabled:bg-slate-50 disabled:text-slate-500 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
            @input="doctorStore.actionError = ''"
          />
        </div>

        <div class="pt-2 flex items-center justify-end border-t border-slate-200">
          <button
            type="submit"
            :disabled="actionLoading"
            class="inline-flex items-center px-5 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-900 bg-slate-900 text-white hover:bg-slate-800 disabled:opacity-50 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
          >
            {{ actionLoading ? 'Starting...' : 'Start Intake' }}
          </button>
        </div>
      </form>
    </template>

    <div
      v-if="actionMessage"
      class="fixed inset-0 z-50 bg-slate-900/50 flex items-center justify-center p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="doctor-info-modal-title"
      @click.self="dismissActionMessage"
    >
      <div class="bg-white border border-slate-200 rounded-md w-full max-w-md p-6 space-y-5">
        <div class="flex items-start justify-between gap-4">
          <div class="flex items-center gap-2.5">
            <Info class="w-5 h-5 text-blue-900 shrink-0" :stroke-width="1.75" />
            <h2 id="doctor-info-modal-title" class="text-base font-semibold text-slate-900">
              Queue Status
            </h2>
          </div>
          <button
            type="button"
            aria-label="Close message"
            class="text-slate-400 hover:text-slate-700 p-1 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
            @click="dismissActionMessage"
          >
            <X class="w-4 h-4" :stroke-width="1.75" />
          </button>
        </div>

        <p class="text-sm text-slate-700 leading-relaxed">
          {{ actionMessage }}
        </p>

        <div class="pt-3 border-t border-slate-200 flex items-center justify-end">
          <button
            type="button"
            class="inline-flex items-center px-5 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-900 bg-slate-900 text-white hover:bg-slate-800 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
            @click="dismissActionMessage"
          >
            OK
          </button>
        </div>
      </div>
    </div>
  </div>
</template>
