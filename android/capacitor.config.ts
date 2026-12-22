import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'com.ramobo.app',
  appName: 'RAMOBO',
  webDir: '../web/dist',
  server: {
    androidScheme: 'https',
  },
};

export default config;
