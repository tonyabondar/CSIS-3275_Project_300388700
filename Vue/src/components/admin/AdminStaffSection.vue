<script setup>
import { computed, reactive, ref } from 'vue';
import { storeToRefs } from 'pinia';
import { Pencil, Plus, Search, Trash2, X } from 'lucide-vue-next';
import StateFeedback from '@/components/StateFeedback.vue';
import { useAdminStore } from '@/stores/admin';

const DEFAULT_STAFF_ROLES = ['Doctor', 'TriageNurse', 'Admin', 'Administration', 'SysAdmin'];

const emit = defineEmits(['unauthenticated', 'refresh']);

const adminStore = useAdminStore();
const { emergencies, staff, staffError, saving, actionError } = storeToRefs(adminStore);

const searchQuery = ref('');
const roleFilter = ref('');
const modalOpen = ref(false);
const editingId = ref(null);
const localError = ref('');
const deleteTarget = ref(null);

const form = reactive({
  userName: '',
  password: '',
  roleSelection: 'Doctor',
  customRole: '',
  emergencyId: '',
  name: '',
  email: '',
  phone: '',
});

const emergencyMap = computed(() => {
  const map = new Map();
  for (const dept of emergencies.value) {
    map.set(String(dept.id), dept);
  }
  return map;
});

const roleOptions = computed(() => {
  const set = new Set(DEFAULT_STAFF_ROLES);
  for (const member of staff.value) {
    if (member.role) {
      set.add(member.role);
    }
  }
  return Array.from(set);
});

const filteredStaff = computed(() => {
  const q = searchQuery.value.trim().toLowerCase();
  return staff.value.filter((member) => {
    if (roleFilter.value && String(member.role) !== String(roleFilter.value)) {
      return false;
    }
    if (!q) {
      return true;
    }
    const hay = [member.id, member.userName, member.name, member.role, member.email, member.phone]
      .filter((val) => val !== null && val !== undefined)
      .join(' ')
      .toLowerCase();
    return hay.includes(q);
  });
});

function getDepartmentLabel(emergencyId) {
  if (emergencyId === null || emergencyId === undefined || emergencyId === '') {
    return 'System-wide';
  }
  const dept = emergencyMap.value.get(String(emergencyId));
  return dept ? `${dept.name} (#${dept.id})` : `Department #${emergencyId}`;
}

function openCreateModal() {
  editingId.value = null;
  form.userName = '';
  form.password = '';
  form.roleSelection = 'Doctor';
  form.customRole = '';
  form.emergencyId = emergencies.value[0] ? String(emergencies.value[0].id) : '';
  form.name = '';
  form.email = '';
  form.phone = '';
  localError.value = '';
  adminStore.actionError = '';
  modalOpen.value = true;
}

function openEditModal(member) {
  editingId.value = member.id;
  form.userName = member.userName || '';
  form.password = '';
  const memberRole = member.role || '';
  if (roleOptions.value.includes(memberRole)) {
    form.roleSelection = memberRole;
    form.customRole = '';
  } else if (memberRole) {
    form.roleSelection = '__custom__';
    form.customRole = memberRole;
  } else {
    form.roleSelection = 'Doctor';
    form.customRole = '';
  }
  form.emergencyId =
    member.emergencyId !== null && member.emergencyId !== undefined
      ? String(member.emergencyId)
      : '';
  form.name = member.name || '';
  form.email = member.email || '';
  form.phone = member.phone || '';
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

function openDeleteModal(member) {
  adminStore.actionError = '';
  deleteTarget.value = member;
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

  const userName = form.userName.trim();
  const role =
    form.roleSelection === '__custom__' ? form.customRole.trim() : form.roleSelection.trim();
  const password = form.password;
  const isCreating = editingId.value === null;

  if (!userName) {
    localError.value = 'Username is required.';
    return;
  }

  if (isCreating && !password) {
    localError.value = 'Password is required when creating a staff member.';
    return;
  }

  if (!role) {
    localError.value = 'Role is required.';
    return;
  }

  const emergencyRaw = String(form.emergencyId ?? '').trim();
  let emergencyId = null;
  if (emergencyRaw) {
    const parsed = Number(emergencyRaw);
    if (!Number.isFinite(parsed)) {
      localError.value = 'Selected emergency department is invalid.';
      return;
    }
    emergencyId = parsed;
  }

  const payload = {
    ...(editingId.value !== null ? { id: editingId.value } : {}),
    userName,
    role,
    emergencyId,
    ...(form.name.trim() ? { name: form.name.trim() } : {}),
    ...(form.email.trim() ? { email: form.email.trim() } : {}),
    ...(form.phone.trim() ? { phone: form.phone.trim() } : {}),
    ...(password ? { password } : {}),
  };

  const status = await adminStore.saveStaff(editingId.value, payload);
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
  const status = await adminStore.removeStaff(deleteTarget.value.id);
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
    <StateFeedback
      v-if="staffError"
      state="error"
      title="Failed to load staff records"
      :message="staffError"
      action-label="Retry"
      @action="emit('refresh')"
    />

    <template v-else>
      <div
        class="bg-white border border-slate-200 rounded-md px-5 py-4 flex flex-col md:flex-row md:items-center justify-between gap-4"
      >
        <div class="flex flex-wrap items-center gap-3 flex-1">
          <div class="relative w-full sm:w-64">
            <label for="admin-staff-search" class="sr-only">Search staff</label>
            <Search
              class="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none"
              :stroke-width="1.75"
            />
            <input
              id="admin-staff-search"
              v-model="searchQuery"
              type="text"
              placeholder="Search username or name..."
              class="w-full h-10 pl-9 pr-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
            />
          </div>

          <div class="w-full sm:w-44">
            <label for="admin-staff-role-filter" class="sr-only">Filter by role</label>
            <select
              id="admin-staff-role-filter"
              v-model="roleFilter"
              class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
            >
              <option value="">All Roles</option>
              <option v-for="roleOpt in roleOptions" :key="roleOpt" :value="roleOpt">
                {{ roleOpt }}
              </option>
            </select>
          </div>

          <span class="text-xs text-slate-500 tabular-nums whitespace-nowrap">
            Showing {{ filteredStaff.length }} of {{ staff.length }} staff members
          </span>
        </div>

        <button
          type="button"
          class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-900 bg-slate-900 text-white hover:bg-slate-800 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
          @click="openCreateModal"
        >
          <Plus class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
          <span>Add Staff Member</span>
        </button>
      </div>

      <StateFeedback
        v-if="!filteredStaff.length"
        state="empty"
        title="No staff members found"
        :message="
          staff.length
            ? 'No staff records match the current search or role filter.'
            : 'No staff accounts were returned by the server.'
        "
        :action-label="staff.length ? 'Clear Filters' : 'Add Staff Member'"
        @action="staff.length ? ((searchQuery = ''), (roleFilter = '')) : openCreateModal()"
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
                  Username
                </th>
                <th
                  scope="col"
                  class="px-5 py-3 text-xs font-medium text-slate-500 whitespace-nowrap"
                >
                  Full Name
                </th>
                <th
                  scope="col"
                  class="px-5 py-3 text-xs font-medium text-slate-500 whitespace-nowrap"
                >
                  Role
                </th>
                <th
                  scope="col"
                  class="px-5 py-3 text-xs font-medium text-slate-500 whitespace-nowrap"
                >
                  Emergency Department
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
                v-for="member in filteredStaff"
                :key="member.id"
                class="h-12 hover:bg-slate-50 transition-colors duration-150"
              >
                <td
                  class="px-5 py-3 text-xs font-mono tabular-nums text-slate-500 whitespace-nowrap"
                >
                  {{ member.id }}
                </td>
                <td
                  class="px-5 py-3 text-sm font-mono font-medium text-slate-900 whitespace-nowrap"
                >
                  {{ member.userName || '—' }}
                </td>
                <td class="px-5 py-3 text-sm text-slate-700 whitespace-nowrap">
                  {{ member.name || '—' }}
                </td>
                <td class="px-5 py-3 text-sm font-medium text-slate-900 whitespace-nowrap">
                  {{ member.role || '—' }}
                </td>
                <td class="px-5 py-3 text-sm text-slate-600 whitespace-nowrap">
                  {{ getDepartmentLabel(member.emergencyId) }}
                </td>
                <td class="px-5 py-3 text-right whitespace-nowrap">
                  <div class="inline-flex items-center justify-end gap-2">
                    <button
                      type="button"
                      class="inline-flex items-center gap-1.5 px-3 py-1.5 min-h-[32px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 transition-colors duration-150 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
                      @click="openEditModal(member)"
                    >
                      <Pencil class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
                      <span>Edit</span>
                    </button>
                    <button
                      type="button"
                      class="inline-flex items-center gap-1.5 px-3 py-1.5 min-h-[32px] text-xs font-medium rounded-md border border-red-200 bg-white text-red-700 hover:bg-red-50 hover:border-red-300 transition-colors duration-150 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
                      @click="openDeleteModal(member)"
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
    </template>

    <div
      v-if="modalOpen"
      class="fixed inset-0 z-50 bg-slate-900/50 flex items-center justify-center p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="staff-modal-title"
      @click.self="closeModal"
    >
      <div class="bg-white border border-slate-200 rounded-md w-full max-w-lg p-6 md:p-8 space-y-5">
        <div class="flex items-start justify-between gap-4">
          <h2 id="staff-modal-title" class="text-base font-semibold text-slate-900">
            {{ editingId !== null ? 'Edit Staff Member' : 'Add Staff Member' }}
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

          <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label for="staff-username" class="block text-xs font-medium text-slate-700 mb-1.5">
                Username *
              </label>
              <input
                id="staff-username"
                v-model.trim="form.userName"
                type="text"
                required
                autocomplete="off"
                placeholder="dr.koval"
                class="w-full h-10 px-3 text-sm font-mono rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
              />
            </div>

            <div>
              <label for="staff-password" class="block text-xs font-medium text-slate-700 mb-1.5">
                {{ editingId !== null ? 'New Password (optional)' : 'Password *' }}
              </label>
              <input
                id="staff-password"
                v-model="form.password"
                type="password"
                :required="editingId === null"
                autocomplete="new-password"
                :placeholder="editingId !== null ? 'Leave blank to keep current' : 'Enter password'"
                class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
              />
            </div>
          </div>

          <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label for="staff-role" class="block text-xs font-medium text-slate-700 mb-1.5">
                Role *
              </label>
              <select
                id="staff-role"
                v-model="form.roleSelection"
                required
                class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
              >
                <option v-for="roleOpt in roleOptions" :key="roleOpt" :value="roleOpt">
                  {{ roleOpt }}
                </option>
                <option value="__custom__">Other (custom role)...</option>
              </select>
            </div>

            <div>
              <label for="staff-emergency" class="block text-xs font-medium text-slate-700 mb-1.5">
                Emergency Department
              </label>
              <select
                id="staff-emergency"
                v-model="form.emergencyId"
                class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
              >
                <option value="">None / System-wide</option>
                <option v-for="dept in emergencies" :key="dept.id" :value="String(dept.id)">
                  {{ dept.name }} (#{{ dept.id }})
                </option>
              </select>
            </div>
          </div>

          <div v-if="form.roleSelection === '__custom__'">
            <label for="staff-custom-role" class="block text-xs font-medium text-slate-700 mb-1.5">
              Custom Role Name *
            </label>
            <input
              id="staff-custom-role"
              v-model.trim="form.customRole"
              type="text"
              required
              placeholder="e.g. TriageNurse"
              class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
            />
          </div>

          <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label for="staff-name" class="block text-xs font-medium text-slate-700 mb-1.5">
                Full Name
              </label>
              <input
                id="staff-name"
                v-model.trim="form.name"
                type="text"
                placeholder="Dr. Koval"
                class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
              />
            </div>

            <div>
              <label for="staff-phone" class="block text-xs font-medium text-slate-700 mb-1.5">
                Phone
              </label>
              <input
                id="staff-phone"
                v-model.trim="form.phone"
                type="tel"
                placeholder="+380671112233"
                class="w-full h-10 px-3 text-sm font-mono tabular-nums rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
              />
            </div>
          </div>

          <div>
            <label for="staff-email" class="block text-xs font-medium text-slate-700 mb-1.5">
              Email
            </label>
            <input
              id="staff-email"
              v-model.trim="form.email"
              type="email"
              placeholder="staff@hospital.org"
              class="w-full h-10 px-3 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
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
              {{ saving ? 'Saving...' : editingId !== null ? 'Save Changes' : 'Create Staff' }}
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
      aria-labelledby="staff-delete-title"
      @click.self="closeDeleteModal"
    >
      <div class="bg-white border border-slate-200 rounded-md w-full max-w-md p-6 space-y-5">
        <div class="flex items-start justify-between gap-4">
          <h2 id="staff-delete-title" class="text-base font-semibold text-slate-900">
            Delete Staff Member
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
          Delete staff account
          <strong class="font-semibold text-slate-900">{{
            deleteTarget.userName || deleteTarget.name || `#${deleteTarget.id}`
          }}</strong>
          (Role: {{ deleteTarget.role || 'Unknown' }})? This action cannot be undone.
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
