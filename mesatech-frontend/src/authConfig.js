const clientId = process.env.REACT_APP_ENTRA_CLIENT_ID || "REEMPLAZAR_CLIENT_ID";
const tenantId = process.env.REACT_APP_ENTRA_TENANT_ID || "REEMPLAZAR_TENANT_ID";
const apiScope = process.env.REACT_APP_API_SCOPE || `api://${clientId}/access_as_user`;

export const API_BASE_URL = (
  process.env.REACT_APP_API_BASE_URL || "http://localhost:8080"
).replace(/\/+$/, "");

export const msalConfig = {
  auth: {
    clientId,
    authority: `https://login.microsoftonline.com/${tenantId}`,
    redirectUri: `${window.location.origin}/`,
    postLogoutRedirectUri: `${window.location.origin}/`,
  },
  cache: {
    cacheLocation: "sessionStorage",
    storeAuthStateInCookie: false,
  },
};

export const loginRequest = {
  scopes: ["openid", "profile", "email", apiScope],
};

export const apiTokenRequest = {
  scopes: [apiScope],
};
