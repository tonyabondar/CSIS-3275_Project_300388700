<script setup>
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue';
import { storeToRefs } from 'pinia';
import { ArrowLeft, CheckCircle2, X } from 'lucide-vue-next';
import QRCode from 'qrcode';
import { RouterLink, useRouter } from 'vue-router';
import PanelTitleCard from '@/components/PanelTitleCard.vue';
import { FRONT_BASE_URL } from '@/config/settings';
import { useAuthStore } from '@/stores/auth';
import { CTAS_LEVELS, useTriageStore } from '@/stores/triage';

const router = useRouter();
const authStore = useAuthStore();
const triageStore = useTriageStore();
const { emergencies, selectedEmergencyId, submitting, submitError } = storeToRefs(triageStore);
const { emergencyId: staffEmergencyId } = storeToRefs(authStore);

const createdTicket = ref(null);
const qrCodeDataUrl = ref('');

const resolvedEmergencyId = computed(
  () => staffEmergencyId.value ?? selectedEmergencyId.value ?? null,
);

const departmentLabel = computed(() => {
  if (resolvedEmergencyId.value === null) {
    return 'Not assigned';
  }
  const match = emergencies.value.find(
    (item) => String(item.id) === String(resolvedEmergencyId.value),
  );
  return match
    ? `${match.name} (#${resolvedEmergencyId.value})`
    : `Department #${resolvedEmergencyId.value}`;
});

const form = reactive({
  name: '',
  birthDate: '',
  phone: '',
  email: '',
  healthCard: '',
  medicalRecordNumber: '',
  levelCTAS: '',
  problemDescription: '',
});

function resetForm() {
  form.name = '';
  form.birthDate = '';
  form.phone = '';
  form.email = '';
  form.healthCard = '';
  form.medicalRecordNumber = '';
  form.levelCTAS = '';
  form.problemDescription = '';
}

function handleAddAnother() {
  createdTicket.value = null;
  qrCodeDataUrl.value = '';
  resetForm();
}

function handleBackToQueue() {
  createdTicket.value = null;
  qrCodeDataUrl.value = '';
  router.push({ name: 'triage' });
}

function handleKeydown(event) {
  if (event.key === 'Escape' && createdTicket.value) {
    handleBackToQueue();
  }
}

async function handleSubmit() {
  if (form.levelCTAS === '' || form.levelCTAS === null || form.levelCTAS === undefined) {
    return;
  }
  try {
    const created = await triageStore.addPatient({
      ...form,
    });

    const responseTicketNumber = created?.ticketNumber ?? created?.ticket_number ?? '';
    const visitorUrl = responseTicketNumber
      ? `${FRONT_BASE_URL}/visitor/${encodeURIComponent(String(responseTicketNumber))}`
      : `${FRONT_BASE_URL}/visitor`;

    try {
      qrCodeDataUrl.value = await QRCode.toDataURL(visitorUrl, {
        width: 176,
        margin: 1,
        color: {
          dark: '#0f172a',
          light: '#ffffff',
        },
      });
    } catch {
      qrCodeDataUrl.value = '';
    }

    createdTicket.value = {
      ticketNumber: responseTicketNumber,
      patientName: created?.name || form.name,
      queueNumber: created?.queueNumber ?? null,
      visitorUrl,
    };
  } catch {
    // Error is surfaced through store submitError
  }
}

onMounted(async () => {
  window.addEventListener('keydown', handleKeydown);
  if (!emergencies.value.length) {
    await triageStore.loadEmergencies();
  }
});

onUnmounted(() => {
  window.removeEventListener('keydown', handleKeydown);
});
</script>

<template>
  <div class="space-y-6 max-w-4xl">
    <div>
      <RouterLink
        to="/triage"
        class="inline-flex items-center gap-1.5 text-xs font-medium text-slate-600 hover:text-slate-900 transition-colors duration-150 whitespace-nowrap focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-blue-900"
      >
        <ArrowLeft class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
        <span>Back to Triage Queue</span>
      </RouterLink>
    </div>

    <PanelTitleCard
      title="Add Patient"
      subtitle="Register a new arrival in the emergency department queue."
    />

    <form
      class="bg-white border border-slate-200 rounded-md p-6 md:p-8 space-y-6"
      @submit.prevent="handleSubmit"
    >
      <div
        v-if="submitError"
        class="border border-red-200 bg-red-50 rounded-md px-4 py-3 text-xs text-red-700"
        role="alert"
      >
        {{ submitError }}
      </div>

      <div
        class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4 pb-6 border-b border-slate-200 text-xs"
      >
        <div>
          <span class="block text-slate-500">Department</span>
          <span class="mt-1 block text-sm font-medium text-slate-900">
            {{ departmentLabel }}
          </span>
        </div>
        <div>
          <span class="block text-slate-500">State</span>
          <span class="mt-1 block font-mono text-sm text-amber-700 font-medium">InLine</span>
        </div>
        <div>
          <span class="block text-slate-500">Office Number</span>
          <span class="mt-1 block font-mono text-sm text-slate-700">null</span>
        </div>
        <div>
          <span class="block text-slate-500">Register &amp; Appointment Time</span>
          <span class="mt-1 block font-mono text-sm text-slate-700">System time on submit</span>
        </div>
        <div>
          <span class="block text-slate-500">Finish Time</span>
          <span class="mt-1 block font-mono text-sm text-slate-700">null</span>
        </div>
      </div>

      <div class="grid grid-cols-1 md:grid-cols-2 gap-6">
        <div>
          <label for="patient-name" class="block text-xs font-medium text-slate-700 mb-1.5">
            Full Name *
          </label>
          <input
            id="patient-name"
            v-model.trim="form.name"
            type="text"
            required
            placeholder="Dmytro Savchenko"
            class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
          />
        </div>

        <div>
          <label for="patient-ctas" class="block text-xs font-medium text-slate-700 mb-1.5">
            Level CTAS *
          </label>
          <select
            id="patient-ctas"
            v-model.number="form.levelCTAS"
            required
            class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
          >
            <option value="" disabled>Select CTAS level</option>
            <option v-for="level in CTAS_LEVELS" :key="level.value" :value="level.value">
              {{ level.label }}
            </option>
          </select>
        </div>

        <div>
          <label for="patient-birth-date" class="block text-xs font-medium text-slate-700 mb-1.5">
            Birth Date *
          </label>
          <input
            id="patient-birth-date"
            v-model="form.birthDate"
            type="date"
            required
            class="w-full h-10 px-3 text-sm font-mono tabular-nums rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
          />
        </div>

        <div>
          <label for="patient-phone" class="block text-xs font-medium text-slate-700 mb-1.5">
            Phone *
          </label>
          <input
            id="patient-phone"
            v-model.trim="form.phone"
            type="tel"
            required
            placeholder="+380671112233"
            class="w-full h-10 px-3 text-sm font-mono tabular-nums rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
          />
        </div>

        <div>
          <label for="patient-email" class="block text-xs font-medium text-slate-700 mb-1.5">
            Email
          </label>
          <input
            id="patient-email"
            v-model.trim="form.email"
            type="email"
            placeholder="patient@example.com"
            class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
          />
        </div>

        <div>
          <label for="patient-health-card" class="block text-xs font-medium text-slate-700 mb-1.5">
            Health Card
          </label>
          <input
            id="patient-health-card"
            v-model.trim="form.healthCard"
            type="text"
            placeholder="HC-10024581"
            class="w-full h-10 px-3 text-sm font-mono rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
          />
        </div>

        <div>
          <label for="patient-mrn" class="block text-xs font-medium text-slate-700 mb-1.5">
            Medical Record Number
          </label>
          <input
            id="patient-mrn"
            v-model="form.medicalRecordNumber"
            type="number"
            min="0"
            placeholder="10241"
            class="w-full h-10 px-3 text-sm font-mono tabular-nums rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
          />
        </div>
      </div>

      <div>
        <label for="patient-problem" class="block text-xs font-medium text-slate-700 mb-1.5">
          Problem Description *
        </label>
        <textarea
          id="patient-problem"
          v-model.trim="form.problemDescription"
          rows="3"
          required
          placeholder="Describe symptoms and triage notes..."
          class="w-full px-3 py-2.5 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
        />
      </div>

      <div class="pt-2 flex items-center justify-end gap-3 border-t border-slate-200">
        <RouterLink
          to="/triage"
          class="inline-flex items-center px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 transition-colors duration-150 whitespace-nowrap shrink-0"
        >
          Cancel
        </RouterLink>
        <button
          type="submit"
          :disabled="submitting"
          class="inline-flex items-center px-5 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-900 bg-slate-900 text-white hover:bg-slate-800 disabled:opacity-50 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
        >
          {{ submitting ? 'Saving...' : 'Add Patient' }}
        </button>
      </div>
    </form>

    <div
      v-if="createdTicket"
      class="fixed inset-0 z-50 bg-slate-900/50 flex items-center justify-center p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="created-ticket-modal-title"
    >
      <div class="bg-white border border-slate-200 rounded-md w-full max-w-lg p-6 md:p-8 space-y-6">
        <div class="flex items-start justify-between gap-4">
          <div class="flex items-center gap-2.5">
            <CheckCircle2 class="w-5 h-5 text-emerald-700 shrink-0" :stroke-width="1.75" />
            <h2 id="created-ticket-modal-title" class="text-lg font-semibold text-slate-900">
              Patient Ticket Issued
            </h2>
          </div>
          <button
            type="button"
            aria-label="Close modal"
            class="text-slate-400 hover:text-slate-700 p-1 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
            @click="handleBackToQueue"
          >
            <X class="w-4 h-4" :stroke-width="1.75" />
          </button>
        </div>

        <div
          class="py-5 border-y border-slate-200 flex flex-col sm:flex-row sm:items-center justify-between gap-6"
        >
          <div class="space-y-2 min-w-0">
            <span class="block text-xs text-slate-500">Ticket Number</span>
            <p class="font-mono text-3xl font-semibold text-slate-900 tabular-nums">
              {{ createdTicket.ticketNumber || '—' }}
            </p>
            <p class="text-sm text-slate-700">
              {{ createdTicket.patientName }}
              <template
                v-if="createdTicket.queueNumber !== null && createdTicket.queueNumber !== undefined"
              >
                · Queue #{{ createdTicket.queueNumber }}
              </template>
            </p>
            <p class="text-xs font-mono text-slate-500 break-all">
              {{ createdTicket.visitorUrl }}
            </p>
          </div>

          <div
            v-if="qrCodeDataUrl"
            class="border border-slate-200 rounded-md bg-white p-2.5 shrink-0 self-start sm:self-center"
          >
            <img
              :src="qrCodeDataUrl"
              :alt="`QR code for ticket ${createdTicket.ticketNumber}`"
              width="160"
              height="160"
              class="block w-40 h-40"
            />
          </div>
        </div>

        <div class="flex flex-wrap items-center justify-end gap-3">
          <button
            type="button"
            class="inline-flex items-center px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
            @click="handleAddAnother"
          >
            Add Another Patient
          </button>
          <button
            type="button"
            class="inline-flex items-center px-5 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-900 bg-slate-900 text-white hover:bg-slate-800 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
            @click="handleBackToQueue"
          >
            Back to Triage Queue
          </button>
        </div>
      </div>
    </div>
  </div>
</template>
