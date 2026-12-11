<script setup>
import { onMounted, ref, watch } from 'vue';
import { storeToRefs } from 'pinia';
import { ArrowLeft } from 'lucide-vue-next';
import { RouterLink, useRouter } from 'vue-router';
import PanelTitleCard from '@/components/PanelTitleCard.vue';
import StateFeedback from '@/components/StateFeedback.vue';
import { CTAS_LEVELS, TICKET_STATES, useTriageStore } from '@/stores/triage';

const props = defineProps({
  ticketId: {
    type: [String, Number],
    required: true,
  },
});

const router = useRouter();
const triageStore = useTriageStore();
const { submitting, submitError } = storeToRefs(triageStore);

const ticket = ref(null);
const loading = ref(false);
const loadError = ref('');

const levelCTAS = ref(3);
const state = ref('InLine');

async function loadPatient() {
  loading.value = true;
  loadError.value = '';
  try {
    const found = await triageStore.resolveTicket(props.ticketId);
    if (!found) {
      loadError.value = `Patient ticket #${props.ticketId} was not found.`;
      return;
    }
    ticket.value = found;
    levelCTAS.value = Number(found.levelCTAS ?? 3);
    state.value = found.state || 'InLine';
  } catch (error) {
    loadError.value = error instanceof Error ? error.message : 'Failed to load patient details.';
  } finally {
    loading.value = false;
  }
}

async function handleSave() {
  if (!ticket.value) {
    return;
  }
  try {
    await triageStore.updatePatient(ticket.value, {
      levelCTAS: levelCTAS.value,
      state: state.value,
    });
    router.push({ name: 'triage' });
  } catch {
    // Error is surfaced through store submitError
  }
}

watch(
  () => props.ticketId,
  () => {
    loadPatient();
  },
);

onMounted(() => {
  loadPatient();
});
</script>

<template>
  <div class="space-y-6 max-w-3xl">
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
      :title="ticket ? ticket.name || `Ticket #${ticket.ticketNumber}` : `Patient #${ticketId}`"
      :subtitle="
        ticket ? `Ticket Number: ${ticket.ticketNumber} · Queue Number: ${ticket.queueNumber}` : ''
      "
    />

    <StateFeedback v-if="loading" state="loading" :rows="4" />

    <StateFeedback
      v-else-if="loadError"
      state="error"
      title="Unable to load patient"
      :message="loadError"
      action-label="Retry"
      @action="loadPatient"
    />

    <form
      v-else-if="ticket"
      class="bg-white border border-slate-200 rounded-md p-6 md:p-8 space-y-6"
      @submit.prevent="handleSave"
    >
      <div
        v-if="submitError"
        class="border border-red-200 bg-red-50 rounded-md px-4 py-3 text-xs text-red-700"
        role="alert"
      >
        {{ submitError }}
      </div>

      <dl class="grid grid-cols-1 sm:grid-cols-2 gap-4 pb-6 border-b border-slate-200 text-sm">
        <div>
          <dt class="text-xs text-slate-500">Ticket Number</dt>
          <dd class="mt-0.5 font-mono tabular-nums font-medium text-slate-900">
            {{ ticket.ticketNumber }}
          </dd>
        </div>
        <div>
          <dt class="text-xs text-slate-500">Queue Number</dt>
          <dd class="mt-0.5 font-mono tabular-nums text-slate-900">{{ ticket.queueNumber }}</dd>
        </div>
        <div>
          <dt class="text-xs text-slate-500">Health Card</dt>
          <dd class="mt-0.5 font-mono text-slate-900">{{ ticket.healthCard || '—' }}</dd>
        </div>
        <div>
          <dt class="text-xs text-slate-500">Medical Record Number</dt>
          <dd class="mt-0.5 font-mono tabular-nums text-slate-900">
            {{ ticket.medicalRecordNumber ?? '—' }}
          </dd>
        </div>
        <div>
          <dt class="text-xs text-slate-500">Phone</dt>
          <dd class="mt-0.5 font-mono tabular-nums text-slate-900">{{ ticket.phone || '—' }}</dd>
        </div>
        <div>
          <dt class="text-xs text-slate-500">Office Number</dt>
          <dd class="mt-0.5 font-mono tabular-nums text-slate-900">
            {{ ticket.officeNumber ?? '' }}
          </dd>
        </div>
        <div class="sm:col-span-2">
          <dt class="text-xs text-slate-500">Problem Description</dt>
          <dd class="mt-0.5 text-slate-900">{{ ticket.problemDescription || '—' }}</dd>
        </div>
      </dl>

      <div class="grid grid-cols-1 sm:grid-cols-2 gap-6">
        <div>
          <label for="edit-ctas" class="block text-xs font-medium text-slate-700 mb-1.5">
            Level CTAS
          </label>
          <select
            id="edit-ctas"
            v-model.number="levelCTAS"
            required
            class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
          >
            <option v-for="level in CTAS_LEVELS" :key="level.value" :value="level.value">
              {{ level.label }}
            </option>
          </select>
        </div>

        <div>
          <label for="edit-state" class="block text-xs font-medium text-slate-700 mb-1.5">
            State
          </label>
          <select
            id="edit-state"
            v-model="state"
            required
            class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
          >
            <option v-for="stateOption in TICKET_STATES" :key="stateOption" :value="stateOption">
              {{ stateOption }}
            </option>
          </select>
        </div>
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
          {{ submitting ? 'Saving...' : 'Save Changes' }}
        </button>
      </div>
    </form>
  </div>
</template>
