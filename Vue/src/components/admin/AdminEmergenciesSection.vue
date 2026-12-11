<script setup>
import { computed, reactive, ref } from 'vue';
import { storeToRefs } from 'pinia';
import { Pencil, Plus, Search, Trash2, X } from 'lucide-vue-next';
import StateFeedback from '@/components/StateFeedback.vue';
import { useAdminStore } from '@/stores/admin';

const emit = defineEmits(['unauthenticated']);

const adminStore = useAdminStore();
const { emergencies, saving, actionError } = storeToRefs(adminStore);

const searchQuery = ref('');
const modalOpen = ref(false);
const editingId = ref(null);
const localError = ref('');
const deleteTarget = ref(null);

const form = reactive({
  name: '',
  city: '',
  address: '',
  latitude: '',
  longitude: '',
});

const filteredEmergencies = computed(() => {
  const q = searchQuery.value.trim().toLowerCase();
  if (!q) {
    return emergencies.value;
  }
  return emergencies.value.filter((dept) => {
    const hay = [dept.id, dept.name, dept.city, dept.address]
      .filter((val) => val !== null && val !== undefined)
      .join(' ')
      .toLowerCase();
    return hay.includes(q);
  });
});

function openCreateModal() {
  editingId.value = null;
  form.name = '';
  form.city = '';
  form.address = '';
  form.latitude = '';
  form.longitude = '';
  localError.value = '';
  adminStore.actionError = '';
  modalOpen.value = true;
}

function openEditModal(dept) {
  editingId.value = dept.id;
  form.name = dept.name || '';
  form.city = dept.city || '';
  form.address = dept.address || '';
  form.latitude =
    dept.latitude !== null && dept.latitude !== undefined ? String(dept.latitude) : '';
  form.longitude =
    dept.longitude !== null && dept.longitude !== undefined ? String(dept.longitude) : '';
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

function openDeleteModal(dept) {
  adminStore.actionError = '';
  deleteTarget.value = dept;
}

function closeDeleteModal() {
  if (saving.value) {
    return;
  }
  deleteTarget.value = null;
  adminStore.actionError = '';
}

function parseOptionalNumber(rawValue, label) {
  const trimmed = String(rawValue ?? '').trim();
  if (!trimmed) {
    return null;
  }
  const parsed = Number(trimmed);
  if (!Number.isFinite(parsed)) {
    throw new Error(`${label} must be a valid number.`);
  }
  return parsed;
}

async function handleSave() {
  localError.value = '';
  adminStore.actionError = '';

  const name = form.name.trim();
  const city = form.city.trim();
  const address = form.address.trim();

  if (!name || !city || !address) {
    localError.value = 'Name, city, and address are required.';
    return;
  }

  let latitude;
  let longitude;
  try {
    latitude = parseOptionalNumber(form.latitude, 'Latitude');
    longitude = parseOptionalNumber(form.longitude, 'Longitude');
  } catch (err) {
    localError.value = err.message;
    return;
  }

  const payload = {
    ...(editingId.value !== null ? { id: editingId.value } : {}),
    name,
    city,
    address,
    latitude,
    longitude,
  };

  const status = await adminStore.saveEmergency(editingId.value, payload);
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
  const status = await adminStore.removeEmergency(deleteTarget.value.id);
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
        <div class="relative w-full sm:max-w-xs">
          <label for="admin-emergency-search" class="sr-only">Search emergencies</label>
          <Search
            class="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none"
            :stroke-width="1.75"
          />
          <input
            id="admin-emergency-search"
            v-model="searchQuery"
            type="text"
            placeholder="Search by name, city, or address..."
            class="w-full h-10 pl-9 pr-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
          />
        </div>
        <span class="text-xs text-slate-500 tabular-nums whitespace-nowrap">
          Showing {{ filteredEmergencies.length }} of {{ emergencies.length }} departments
        </span>
      </div>

      <button
        type="button"
        class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-900 bg-slate-900 text-white hover:bg-slate-800 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
        @click="openCreateModal"
      >
        <Plus class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
        <span>Add Emergency</span>
      </button>
    </div>

    <StateFeedback
      v-if="!filteredEmergencies.length"
      state="empty"
      title="No emergency departments"
      :message="
        emergencies.length
          ? 'No departments match the current search filter.'
          : 'No emergency departments have been configured yet.'
      "
      :action-label="emergencies.length ? 'Clear Search' : 'Add Emergency'"
      @action="emergencies.length ? (searchQuery = '') : openCreateModal()"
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
                Department Name
              </th>
              <th
                scope="col"
                class="px-5 py-3 text-xs font-medium text-slate-500 whitespace-nowrap"
              >
                City
              </th>
              <th
                scope="col"
                class="px-5 py-3 text-xs font-medium text-slate-500 whitespace-nowrap"
              >
                Address
              </th>
              <th
                scope="col"
                class="px-5 py-3 text-xs font-medium text-slate-500 whitespace-nowrap"
              >
                Coordinates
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
              v-for="dept in filteredEmergencies"
              :key="dept.id"
              class="h-12 hover:bg-slate-50 transition-colors duration-150"
            >
              <td class="px-5 py-3 text-xs font-mono tabular-nums text-slate-500 whitespace-nowrap">
                {{ dept.id }}
              </td>
              <td class="px-5 py-3 text-sm font-medium text-slate-900 whitespace-nowrap">
                {{ dept.name }}
              </td>
              <td class="px-5 py-3 text-sm text-slate-600 whitespace-nowrap">
                {{ dept.city || '—' }}
              </td>
              <td class="px-5 py-3 text-sm text-slate-600">
                {{ dept.address || '—' }}
              </td>
              <td class="px-5 py-3 text-xs font-mono tabular-nums text-slate-600 whitespace-nowrap">
                <template v-if="dept.latitude !== null && dept.longitude !== null">
                  {{ dept.latitude }}, {{ dept.longitude }}
                </template>
                <template v-else>—</template>
              </td>
              <td class="px-5 py-3 text-right whitespace-nowrap">
                <div class="inline-flex items-center justify-end gap-2">
                  <button
                    type="button"
                    class="inline-flex items-center gap-1.5 px-3 py-1.5 min-h-[32px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 transition-colors duration-150 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
                    @click="openEditModal(dept)"
                  >
                    <Pencil class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
                    <span>Edit</span>
                  </button>
                  <button
                    type="button"
                    class="inline-flex items-center gap-1.5 px-3 py-1.5 min-h-[32px] text-xs font-medium rounded-md border border-red-200 bg-white text-red-700 hover:bg-red-50 hover:border-red-300 transition-colors duration-150 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
                    @click="openDeleteModal(dept)"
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
      aria-labelledby="emergency-modal-title"
      @click.self="closeModal"
    >
      <div class="bg-white border border-slate-200 rounded-md w-full max-w-lg p-6 md:p-8 space-y-5">
        <div class="flex items-start justify-between gap-4">
          <h2 id="emergency-modal-title" class="text-base font-semibold text-slate-900">
            {{ editingId !== null ? 'Edit Emergency Department' : 'Add Emergency Department' }}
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
            <label for="emergency-name" class="block text-xs font-medium text-slate-700 mb-1.5">
              Department Name *
            </label>
            <input
              id="emergency-name"
              v-model.trim="form.name"
              type="text"
              required
              placeholder="Central Rescue Service"
              class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
            />
          </div>

          <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label for="emergency-city" class="block text-xs font-medium text-slate-700 mb-1.5">
                City *
              </label>
              <input
                id="emergency-city"
                v-model.trim="form.city"
                type="text"
                required
                placeholder="Kyiv"
                class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
              />
            </div>

            <div>
              <label
                for="emergency-address"
                class="block text-xs font-medium text-slate-700 mb-1.5"
              >
                Address *
              </label>
              <input
                id="emergency-address"
                v-model.trim="form.address"
                type="text"
                required
                placeholder="13 Volodymyrska St"
                class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
              />
            </div>
          </div>

          <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label for="emergency-lat" class="block text-xs font-medium text-slate-700 mb-1.5">
                Latitude
              </label>
              <input
                id="emergency-lat"
                v-model="form.latitude"
                type="number"
                step="any"
                placeholder="50.45466"
                class="w-full h-10 px-3 text-sm font-mono tabular-nums rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
              />
            </div>

            <div>
              <label for="emergency-lng" class="block text-xs font-medium text-slate-700 mb-1.5">
                Longitude
              </label>
              <input
                id="emergency-lng"
                v-model="form.longitude"
                type="number"
                step="any"
                placeholder="30.51624"
                class="w-full h-10 px-3 text-sm font-mono tabular-nums rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
              />
            </div>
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
              {{ saving ? 'Saving...' : editingId !== null ? 'Save Changes' : 'Create Department' }}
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
      aria-labelledby="emergency-delete-title"
      @click.self="closeDeleteModal"
    >
      <div class="bg-white border border-slate-200 rounded-md w-full max-w-md p-6 space-y-5">
        <div class="flex items-start justify-between gap-4">
          <h2 id="emergency-delete-title" class="text-base font-semibold text-slate-900">
            Delete Emergency Department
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
          Delete <strong class="font-semibold text-slate-900">{{ deleteTarget.name }}</strong> (ID
          #{{ deleteTarget.id }})? This action cannot be undone.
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
