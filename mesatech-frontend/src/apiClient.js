import { InteractionRequiredAuthError } from "@azure/msal-browser";
import { API_BASE_URL, apiTokenRequest } from "./authConfig";

export async function acquireAccessToken(instance, account) {
  try {
    const response = await instance.acquireTokenSilent({
      ...apiTokenRequest,
      account,
    });
    return response.accessToken;
  } catch (error) {
    if (error instanceof InteractionRequiredAuthError) {
      await instance.acquireTokenRedirect({
        ...apiTokenRequest,
        account,
      });
      return null;
    }
    throw error;
  }
}

export async function apiRequest(instance, account, method, path, body = null) {
  const token = await acquireAccessToken(instance, account);
  if (!token) {
    throw new Error("Redirigiendo a Microsoft Entra ID para renovar el token...");
  }

  const headers = {
    Authorization: `Bearer ${token}`,
    Accept: "application/json",
  };
  if (body !== null) {
    headers["Content-Type"] = "application/json";
  }

  const res = await fetch(`${API_BASE_URL}${path}`, {
    method,
    headers,
    body: body !== null ? JSON.stringify(body) : undefined,
  });

  const text = await res.text();
  let data = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = { raw: text };
  }

  if (!res.ok) {
    const msg =
      (data && (data.message || data.error)) ||
      `Error HTTP ${res.status} (${res.statusText})`;
    const err = new Error(msg);
    err.status = res.status;
    err.data = data;
    throw err;
  }

  return data;
}

export async function apiRequestSinToken(path) {
  const res = await fetch(`${API_BASE_URL}${path}`, {
    method: "GET",
    headers: { Accept: "application/json" },
  });
  const text = await res.text();
  return { status: res.status, body: text };
}
