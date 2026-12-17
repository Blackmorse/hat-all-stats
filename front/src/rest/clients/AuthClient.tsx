import ax from 'axios';
import { UserContext } from '../models/UserContext';

const axios = ax.create({ baseURL: import.meta.env.VITE_HATTID_SERVER_URL })

// The session token goes in a header, so it doesn't end up in URLs (access logs, browser history)
export function authHeaders(requestToken: string) {
	return { Authorization: `Bearer ${requestToken}` }
}

export async function userContext(requestToken: string) {
	return await axios.get<UserContext>(`/api/oauth/userContext`, { headers: authHeaders(requestToken) });
}

export async function requestToken() {
	return await axios.get<string>(`/api/oauth/requestToken`);
}

export async function callback(oauthToken: string, oauthVerifier: string) {
	return await axios.post<UserContext>(`/api/oauth/callback`, { oauthToken, oauthVerifier });
}
