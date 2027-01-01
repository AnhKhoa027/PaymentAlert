interface FirebaseWebConfig {
  apiKey?: string;
  authDomain?: string;
  projectId?: string;
}

export function isFirebaseWebConfigured(config: FirebaseWebConfig): config is Required<FirebaseWebConfig> {
  return config.projectId === "paymentalert-dfcad" &&
    config.authDomain === `${config.projectId}.firebaseapp.com` &&
    typeof config.apiKey === "string" && /^AIza[A-Za-z0-9_-]{35}$/.test(config.apiKey);
}

export function isLocalWebEndpoint(value: string, dev: boolean) {
  return dev && /^http:\/\/(localhost|127\.0\.0\.1):[0-9]{1,5}\/?$/.test(value);
}
