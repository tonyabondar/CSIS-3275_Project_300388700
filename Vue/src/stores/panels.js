import { computed, ref } from 'vue';
import { defineStore } from 'pinia';

export const SYSTEM_TITLE = 'QueueCare';

export const PANELS = {
  home: {
    id: 'home',
    title: 'Workspaces',
    navLabel: 'Home',
    path: '/',
  },
  ticket: {
    id: 'ticket',
    title: 'Enter Ticket Number',
    navLabel: 'Ticket Number',
    path: '/visitor',
  },
  dashboard: {
    id: 'dashboard',
    title: 'Dashboard',
    navLabel: 'Dashboard',
    path: '/dashboard',
  },
  triage: {
    id: 'triage',
    title: 'Triage Nurse',
    navLabel: 'Triage Nurse',
    path: '/triage',
  },
  doctor: {
    id: 'doctor',
    title: 'Doctor',
    navLabel: 'Doctor',
    path: '/doctor',
  },
  admin: {
    id: 'admin',
    title: 'Administration',
    navLabel: 'Admin',
    path: '/admin',
  },
};

export const usePanelsStore = defineStore('panels', () => {
  const activePanelId = ref('home');

  const panelsList = computed(() => [
    PANELS.home,
    PANELS.ticket,
    PANELS.dashboard,
    PANELS.triage,
    PANELS.doctor,
    PANELS.admin,
  ]);
  const activePanel = computed(() => PANELS[activePanelId.value] || PANELS.home);
  const isHome = computed(() => activePanelId.value === 'home');

  function setActivePanel(panelId) {
    if (panelId && PANELS[panelId]) {
      activePanelId.value = panelId;
    } else {
      activePanelId.value = 'home';
    }
  }

  return {
    systemTitle: SYSTEM_TITLE,
    panels: PANELS,
    panelsList,
    activePanelId,
    activePanel,
    isHome,
    setActivePanel,
  };
});
