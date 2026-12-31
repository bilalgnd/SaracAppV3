import { contextBridge, ipcRenderer } from 'electron'
import { electronAPI } from '@electron-toolkit/preload'

// Custom APIs for renderer
const api = {
  getOrders: () => ipcRenderer.invoke('get-orders'),
  getMenu: () => ipcRenderer.invoke('get-menu'),
  getSettings: () => ipcRenderer.invoke('get-settings'),
  getPrinters: () => ipcRenderer.invoke('get-printers'),
  getNextQueueNo: () => ipcRenderer.invoke('get-next-queue-no'),
  selectDirectory: () => ipcRenderer.invoke('select-directory'),
  getTvLink: () => ipcRenderer.invoke('get-tv-link'),
  getSpotifyLoginLink: () => ipcRenderer.invoke('get-spotify-login-link'),
  openTrendyolLogs: () => ipcRenderer.invoke('open-trendyol-logs'),
  getTrendyolStatus: () => ipcRenderer.invoke('get-trendyol-status'),
  testTrendyolConnection: () => ipcRenderer.invoke('test-trendyol-connection'),
  triggerTrendyolPoll: () => ipcRenderer.invoke('trigger-trendyol-poll'),
  getTrendyolStoreStatus: () => ipcRenderer.invoke('get-trendyol-store-status'),
  updateTrendyolStoreStatus: (status: 'OPEN' | 'CLOSED') => ipcRenderer.invoke('update-trendyol-store-status', status),
  restartTvTunnel: () => ipcRenderer.invoke('restart-tv-tunnel'),
  saveOrders: (orders: any[]) => ipcRenderer.send('save-orders', orders),
  mergeOrders: (payload: { orderIds?: string[]; customerNames?: string[]; customName?: string; tableEmoji?: string }) => ipcRenderer.invoke('merge-orders', payload),
  saveSettings: (settings: any) => ipcRenderer.send('save-settings', settings),
  printReceipt: (data: any) => ipcRenderer.send('print-receipt', data),
  exitApp: () => ipcRenderer.send('exit-app'),
  sendUpdateToPhones: (url: string) => ipcRenderer.send('send-update-to-phones', url),
  updateDailyTotal: (total: number) => ipcRenderer.send('update-daily-total', total),
  savePastOrder: (order: any) => ipcRenderer.send('save-past-order', order),
  deletePastOrder: (index: number) => ipcRenderer.send('delete-past-order', index),
  clearPastOrders: () => ipcRenderer.send('clear-past-orders'),
  dumpOcrLog: (text: string) => ipcRenderer.send('dump-ocr-log', text),
  logSystemEvent: (message: string, type?: 'info' | 'success' | 'warning' | 'error') => ipcRenderer.send('log-system-event', { message, type }),
  getNetworkStatus: () => ipcRenderer.invoke('get-network-status'),
  getPastOrders: () => ipcRenderer.invoke('get-past-orders'),
  saveMenu: (menu: any) => ipcRenderer.send('save-menu', menu),
  importApiKeys: () => ipcRenderer.invoke('import-api-keys'),
  exportApiKeys: (settings: any) => ipcRenderer.invoke('export-api-keys', settings),
  login: (credentials: any) => ipcRenderer.invoke('login', credentials),
  register: (credentials: any) => ipcRenderer.invoke('register', credentials),
  exportMenu: (token?: string) => ipcRenderer.invoke('export-menu', token),
  importMenu: (token: string, data: any) => ipcRenderer.invoke('import-menu', { token, data }),
  getPairCode: () => ipcRenderer.invoke('get-pair-code'),
  refreshPairCode: () => ipcRenderer.invoke('refresh-pair-code'),
  
  checkForUpdates: () => ipcRenderer.invoke('check-for-updates'),
  downloadUpdate: () => ipcRenderer.invoke('download-update'),
  installUpdate: () => ipcRenderer.invoke('install-update'),
  
  onUpdaterEvent: (callback: (action: string, data?: any) => void) => {
    const subscription = (_event: any, args: any) => callback(args.action, args.data)
    ipcRenderer.on('updater-event', subscription)
    return subscription
  },
  offUpdaterEvent: (subscription: any) => {
    ipcRenderer.removeListener('updater-event', subscription)
  },

  onServerEvent: (callback: (action: string, data?: any) => void) => {
    const subscription = (_event: any, args: any) => {
      const payload = args.data !== undefined ? args.data : args.status !== undefined ? args.status : args;
      callback(args.action, payload);
    }
    ipcRenderer.on('server-event', subscription)
    return subscription
  },
  offServerEvent: (subscription: any) => {
    ipcRenderer.removeListener('server-event', subscription)
  },
  onProcessPdf: (callback: (data: any) => void) => {
    const subscription = (_event: any, args: any) => {
      console.log('IPC process-pdf tetiklendi, callback çağrılıyor...');
      callback(args);
    };
    ipcRenderer.on('process-pdf', subscription)
    return subscription
  },
  offProcessPdf: (subscription: any) => {
    ipcRenderer.removeListener('process-pdf', subscription)
  },
  updatePrice: (productName: string, portion: string, price: number) => ipcRenderer.invoke('update-price', { productName, portion, price }),
  updateTgoOrderStatus: (packageId: string, statusType: string) => ipcRenderer.invoke('update-tgo-order-status', { packageId, statusType }),
  minimizeWindow: () => ipcRenderer.invoke('minimize-window'),
  maximizeWindow: () => ipcRenderer.invoke('maximize-window'),
  closeWindow: () => ipcRenderer.invoke('close-window')
}

if (process.contextIsolated) {
  try {
    contextBridge.exposeInMainWorld('electron', electronAPI)
    contextBridge.exposeInMainWorld('api', api)
  } catch (error) {
    console.error(error)
  }
} else {
  // @ts-ignore (define in dts)
  window.electron = electronAPI
  // @ts-ignore (define in dts)
  window.api = api
}

