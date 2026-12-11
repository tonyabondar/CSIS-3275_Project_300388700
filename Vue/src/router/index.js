import { createRouter, createWebHistory } from 'vue-router';
import { SYSTEM_TITLE, usePanelsStore } from '@/stores/panels';
import HomeView from '@/views/HomeView.vue';

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      name: 'home',
      component: HomeView,
      meta: {
        panel: 'home',
        title: 'Workspaces',
      },
    },
    {
      path: '/departments/:emergencyId',
      name: 'department-details',
      props: true,
      component: () => import('@/views/DepartmentDetailsView.vue'),
      meta: {
        panel: 'home',
        title: 'Department Details',
      },
    },
    {
      path: '/visitor/:ticketNumber?',
      name: 'visitor-panel',
      props: true,
      component: () => import('@/views/visitor/visitorPanel.vue'),
      meta: {
        panel: 'ticket',
        title: 'Enter Ticket Number',
      },
    },
    {
      path: '/dashboard',
      name: 'dashboard',
      component: () => import('@/views/dashboard/dashboard.vue'),
      meta: {
        panel: 'dashboard',
        title: 'Dashboard',
      },
    },
    {
      path: '/dashboard/queue/:emergencyId',
      name: 'dashboard-queue',
      props: true,
      component: () => import('@/views/dashboard/QueuePanelView.vue'),
      meta: {
        panel: 'dashboard',
        title: 'Queue Status',
      },
    },
    {
      path: '/triage',
      name: 'triage',
      component: () => import('@/views/triage/TriageQueueView.vue'),
      meta: {
        panel: 'triage',
        title: 'Triage Nurse',
      },
    },
    {
      path: '/triage/new',
      name: 'triage-add',
      component: () => import('@/views/triage/TriageAddPatientView.vue'),
      meta: {
        panel: 'triage',
        title: 'Add Patient',
      },
    },
    {
      path: '/triage/patient/:ticketId',
      name: 'triage-edit',
      props: true,
      component: () => import('@/views/triage/TriageEditPatientView.vue'),
      meta: {
        panel: 'triage',
        title: 'Edit Patient',
      },
    },
    {
      path: '/doctor',
      name: 'doctor',
      component: () => import('@/views/doctor/DoctorPanelView.vue'),
      meta: {
        panel: 'doctor',
        title: 'Doctor',
      },
    },
    {
      path: '/admin',
      name: 'admin',
      component: () => import('@/views/admin/AdminPanelView.vue'),
      meta: {
        panel: 'admin',
        title: 'Administration',
      },
    },
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/LoginView.vue'),
      meta: {
        panel: 'login',
        title: 'Sign In',
      },
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/',
    },
  ],
});

router.afterEach((to) => {
  const panelsStore = usePanelsStore();
  const panelId = typeof to.meta.panel === 'string' ? to.meta.panel : 'home';
  panelsStore.setActivePanel(panelId);

  const pageTitle = typeof to.meta.title === 'string' ? to.meta.title : '';
  document.title = pageTitle ? `${pageTitle} — ${SYSTEM_TITLE}` : SYSTEM_TITLE;
});

export default router;
