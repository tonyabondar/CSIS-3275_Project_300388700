<script setup>
import { computed, reactive, ref } from 'vue';
import { storeToRefs } from 'pinia';
import { Pencil, Plus, Trash2, X } from 'lucide-vue-next';
import StateFeedback from '@/components/StateFeedback.vue';
import { useAdminStore } from '@/stores/admin';
import { isDoctorRole } from '@/stores/auth';

const emit = defineEmits(['unauthenticated']);

const adminStore = useAdminStore();
const { emergencies, offices, staff, isSysAdmin, saving, actionError } = storeToRefs(adminStore);

const filterEmergencyId = ref('');
const modalOpen = ref(false);
const editingId = ref(null);
const localError = ref('');
const deleteTarget = ref(null);

const form = reactive({
  number: '',
  emergencyId: '',
  doctorId: '',
});

const emergencyMap = computed(() => {
  const map = new Map();
  for (const dept of emergencies.value) {
    map.set(String(dept.id), dept);
  }
  return map;
});

const staffMap = computed(() => {
  const map = new Map();
  for (const member of staff.value) {
    map.set(String(member.id), member);
  }
  return map;
});

const doctorCandidates = computed(() => staff.value.filter((member) => isDoctorRole(member.role)));

const filteredOffices = computed(() => {
  if (!filterEmergencyId.value) {
    return offices.value;
  }
  return offices.value.filter(
    (office) => String(office.emergencyId) === String(filterEmergencyId.value),
  );
});

function getDepartmentLabel(emergencyId) {
  if (emergencyId === null || emergencyId === undefined || emergencyId === '') {
    return '—';
  }
  const dept = emergencyMap.value.get(String(emergencyId));
  return dept ? `${dept.name} (#${dept.id})` : `Department #${emergencyId}`;
}

function getDoctorLabel(doctorId) {
  if (doctorId === null || doctorId === undefined || doctorId === '') {
    return 'Unassigned';
  }
  const member = staffMap.value.get(String(doctorId));
  if (member) {
    const label = member.name || member.userName || `User #${member.id}`;
    return `${label} (#${member.id})`;
  }
  return `Doctor #${doctorId}`;
}

function openCreateModal() {
  editingId.value = null;
  form.number = '';
  form.emergencyId =
    filterEmergencyId.value || (emergencies.value[0] ? String(emergencies.value[0].id) : '');
  form.doctorId = '';
  localError.value = '';
  adminStore.actionError = '';
  modalOpen.value = true;
}

function openEditModal(office) {
  editingId.value = office.id;
  form.number = office.number !== null && office.number !== undefined ? String(office.number) : '';
  form.emergencyId =
    office.emergencyId !== null && office.emergencyId !== undefined
      ? String(office.emergencyId)
      : '';
  form.doctorId =
    office.doctorId !== null && office.doctorId !== undefined ? String(office.doctorId) : '';
  localError.value = '';
  adminStore.actionError = '';
  modalOpen.value = true;
}

function closeModal() {
  if (saving.value) {
    return;
  }
  modalOpen.value = false;
  localError.value = '';
  adminStore.actionError = '';
}

function openDeleteModal(office) {
  adminStore.actionError = '';
  deleteTarget.value = office;
}

function closeDeleteModal() {
  if (saving.value) {
    return;
  }
  deleteTarget.value = null;
  adminStore.actionError = '';
}

async function handleSave() {
  localError.value = '';
  adminStore.actionError = '';

  const numberRaw = String(form.number ?? '').trim();
  const emergencyRaw = String(form.emergencyId ?? '').trim();
  const doctorRaw = String(form.doctorId ?? '').trim();

  if (!numberRaw) {
    localError.value = 'Office number is required.';
    return;
  }

  const parsedNumber = Number(numberRaw);
  if (!Number.isFinite(parsedNumber) || parsedNumber <= 0) {
    localError.value = 'Office number must be a positive number.';
    return;
  }

  if (!emergencyRaw) {
    localError.value = 'Emergency department is required.';
    return;
  }

  const parsedEmergencyId = Number(emergencyRaw);
  if (!Number.isFinite(parsedEmergencyId)) {
    localError.value = 'Selected emergency department is invalid.';
    return;
  }

  let parsedDoctorId = null;
  if (doctorRaw) {
    parsedDoctorId = Number(doctorRaw);
    if (!Number.isFinite(parsedDoctorId)) {
      localError.value = 'Doctor ID must be a valid number.';
      return;
    }
  }

  const payload = {
    ...(editingId.value !== null ? { id: editingId.value } : {}),
    number: parsedNumber,
    emergencyId: parsedEmergencyId,
    doctorId: parsedDoctorId,
  };

  const status = await adminStore.saveOffice(editingId.value, payload);
  if (status === 'unauthenticated') {
    modalOpen.value = false;
    emit('unauthenticated');
    return;
  }
  if (status === 'ready') {
    modalOpen.value = false;
  }
}

async function handleConfirmDelete() {
  if (!deleteTarget.value) {
    return;
  }
  const status = await adminStore.removeOffice(deleteTarget.value.id);
  if (status === 'unauthenticated') {
    deleteTarget.value = null;
    emit('unauthenticated');
    return;
  }
  if (status === 'ready') {
    deleteTarget.value = null;
  }
}
</script>

<template>
  <div class="space-y-4">
    <div
      class="bg-white border border-slate-200 rounded-md px-5 py-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4"
    >
      <div class="flex flex-wrap items-center gap-4 flex-1">
        <div class="w-full sm:max-w-xs">
          <label for="admin-office-filter" class="sr-only">Filter by emergency department</label>
          <select
            id="admin-office-filter"
            v-model="filterEmergencyId"
            class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
          >
            <option value="">All Emergency Departments</option>
            <option v-for="dept in emergencies" :key="dept.id" :value="String(dept.id)">
              {{ dept.name }} (#{{ dept.id }})
            </option>
          </select>
        </div>

        <span class="text-xs text-slate-500 tabular-nums whitespace-nowrap">
          Showing {{ filteredOffices.length }} of {{ offices.length }} offices
        </span>
      </div>

      <button
        type="button"
        class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-900 bg-slate-900 text-white hover:bg-slate-800 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
        @click="openCreateModal"
      >
        <Plus class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
        <span>Add Office</span>
      </button>
    </div>

    <StateFeedback
      v-if="!filteredOffices.length"
      state="empty"
      title="No offices found"
      :message="
        offices.length
          ? 'No offices belong to the selected department.'
          : 'No consultation offices have been configured yet.'
      "
      :action-label="offices.length ? 'Show All Offices' : 'Add Office'"
      @action="offices.length ? (filterEmergencyId = '') : openCreateModal()"
    />

    <div v-else class="bg-white border border-slate-200 rounded-md overflow-hidden">
      <div class="overflow-x-auto">
        <table class="w-full border-collapse text-left">
          <thead>
            <tr class="bg-slate-50 border-b border-slate-200">
              <th
                scope="col"
                class="px-5 py-3 text-xs font-medium text-slate-500 whitespace-nowrap"
              >
                ID
              </th>
              <th
                scope="col"
                class="px-5 py-3 text-xs font-medium text-slate-500 whitespace-nowrap"
              >
                Office Number
              </th>
              <th
                scope="col"
                class="px-5 py-3 text-xs font-medium text-slate-500 whitespace-nowrap"
              >
                Emergency Department
              </th>
              <th
                scope="col"
                class="px-5 py-3 text-xs font-medium text-slate-500 whitespace-nowrap"
              >
                Assigned Doctor
              </th>
              <th
                scope="col"
                class="px-5 py-3 text-xs font-medium text-slate-500 text-right whitespace-nowrap"
              >
                Actions
              </th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-200">
            <tr
              v-for="office in filteredOffices"
              :key="office.id"
              class="h-12 hover:bg-slate-50 transition-colors duration-150"
            >
              <td class="px-5 py-3 text-xs font-mono tabular-nums text-slate-500 whitespace-nowrap">
                {{ office.id }}
              </td>
              <td
                class="px-5 py-3 text-sm font-mono font-semibold tabular-nums text-slate-900 whitespace-nowrap"
              >
                {{ office.number }}
              </td>
              <td class="px-5 py-3 text-sm text-slate-700 whitespace-nowrap">
                {{ getDepartmentLabel(office.emergencyId) }}
              </td>
              <td class="px-5 py-3 text-sm text-slate-600 whitespace-nowrap">
                {{ getDoctorLabel(office.doctorId) }}
              </td>
              <td class="px-5 py-3 text-right whitespace-nowrap">
                <div class="inline-flex items-center justify-end gap-2">
                  <button
                    type="button"
                    class="inline-flex items-center gap-1.5 px-3 py-1.5 min-h-[32px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 transition-colors duration-150 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
                    @click="openEditModal(office)"
                  >
                    <Pencil class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
                    <span>Edit</span>
                  </button>
                  <button
                    type="button"
                    class="inline-flex items-center gap-1.5 px-3 py-1.5 min-h-[32px] text-xs font-medium rounded-md border border-red-200 bg-white text-red-700 hover:bg-red-50 hover:border-red-300 transition-colors duration-150 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
                    @click="openDeleteModal(office)"
                  >
                    <Trash2 class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
                    <span>Delete</span>
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <div
      v-if="modalOpen"
      class="fixed inset-0 z-50 bg-slate-900/50 flex items-center justify-center p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="office-modal-title"
      @click.self="closeModal"
    >
      <div class="bg-white border border-slate-200 rounded-md w-full max-w-md p-6 md:p-8 space-y-5">
        <div class="flex items-start justify-between gap-4">
          <h2 id="office-modal-title" class="text-base font-semibold text-slate-900">
            {{ editingId !== null ? 'Edit Office' : 'Add Office' }}
          </h2>
          <button
            type="button"
            aria-label="Close modal"
            class="text-slate-400 hover:text-slate-700 p-1 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
            @click="closeModal"
          >
            <X class="w-4 h-4" :stroke-width="1.75" />
          </button>
        </div>

        <form class="space-y-4" @submit.prevent="handleSave">
          <div
            v-if="localError || actionError"
            role="alert"
            class="border border-red-200 bg-red-50 rounded-md p-3 text-xs text-red-800"
          >
            {{ localError || actionError }}
          </div>

          <div>
            <label for="office-number" class="block text-xs font-medium text-slate-700 mb-1.5">
              Office Number *
            </label>
            <input
              id="office-number"
              v-model="form.number"
              type="number"
              min="1"
              required
              placeholder="101"
              class="w-full h-10 px-3 text-sm font-mono tabular-nums rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
            />
          </div>

          <div>
            <label for="office-emergency" class="block text-xs font-medium text-slate-700 mb-1.5">
              Emergency Department *
            </label>
            <select
              id="office-emergency"
              v-model="form.emergencyId"
              required
              class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
            >
              <option value="" disabled>Select department</option>
              <option v-for="dept in emergencies" :key="dept.id" :value="String(dept.id)">
                {{ dept.name }} (#{{ dept.id }})
              </option>
            </select>
          </div>

          <div>
            <label for="office-doctor" class="block text-xs font-medium text-slate-700 mb-1.5">
              Assigned Doctor (optional)
            </label>
            <select
              v-if="isSysAdmin && doctorCandidates.length"
              id="office-doctor"
              v-model="form.doctorId"
              class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
            >
              <option value="">Unassigned</option>
              <option v-for="doc in doctorCandidates" :key="doc.id" :value="String(doc.id)">
                {{ doc.name || doc.userName }} (#{{ doc.id }})
              </option>
            </select>
            <input
              v-else
              id="office-doctor"
              v-model="form.doctorId"
              type="number"
              min="1"
              placeholder="Leave blank if unassigned"
              class="w-full h-10 px-3 text-sm font-mono tabular-nums rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
            />
          </div>

          <div class="pt-4 border-t border-slate-200 flex items-center justify-end gap-3">
            <button
              type="button"
              :disabled="saving"
              class="inline-flex items-center px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 disabled:opacity-50 transition-colors duration-150 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
              @click="closeModal"
            >
              Cancel
            </button>
            <button
              type="submit"
              :disabled="saving"
              class="inline-flex items-center px-5 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-900 bg-slate-900 text-white hover:bg-slate-800 disabled:opacity-50 transition-colors duration-150 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
            >
              {{ saving ? 'Saving...' : editingId !== null ? 'Save Changes' : 'Create Office' }}
            </button>
          </div>
        </form>
      </div>
    </div>

    <div
      v-if="deleteTarget"
      class="fixed inset-0 z-50 bg-slate-900/50 flex items-center justify-center p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="office-delete-title"
      @click.self="closeDeleteModal"
    >
      <div class="bg-white border border-slate-200 rounded-md w-full max-w-md p-6 space-y-5">
        <div class="flex items-start justify-between gap-4">
          <h2 id="office-delete-title" class="text-base font-semibold text-slate-900">
            Delete Office
          </h2>
          <button
            type="button"
            aria-label="Close modal"
            class="text-slate-400 hover:text-slate-700 p-1 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
            @click="closeDeleteModal"
          >
            <X class="w-4 h-4" :stroke-width="1.75" />
          </button>
        </div>

        <div
          v-if="actionError"
          role="alert"
          class="border border-red-200 bg-red-50 rounded-md p-3 text-xs text-red-800"
        >
          {{ actionError }}
        </div>

        <p class="text-sm text-slate-700 leading-relaxed">
          Delete
          <strong class="font-semibold text-slate-900">Office #{{ deleteTarget.number }}</strong>
          ({{ getDepartmentLabel(deleteTarget.emergencyId) }})? This action cannot be undone.
        </p>

        <div class="pt-3 border-t border-slate-200 flex items-center justify-end gap-3">
          <button
            type="button"
            :disabled="saving"
            class="inline-flex items-center px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 disabled:opacity-50 transition-colors duration-150 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
            @click="closeDeleteModal"
          >
            Cancel
          </button>
          <button
            type="button"
            :disabled="saving"
            class="inline-flex items-center px-5 py-2 min-h-[40px] text-xs font-medium rounded-md border border-red-700 bg-red-700 text-white hover:bg-red-800 disabled:opacity-50 transition-colors duration-150 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
            @click="handleConfirmDelete"
          >
            {{ saving ? 'Deleting...' : 'Delete' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>
