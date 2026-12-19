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

// Starts the CHPP OAuth flow: Hattrick asks the user to authorize Hattid and redirects back to /login.
// The URL holds the future session token, so it isn't logged
export async function loginWithHattrick() {
	localStorage.removeItem("request_token")
	const response = await requestToken()
	if (response.status === 200) {
		window.location.href = response.data
	}
}

export async function callback(oauthToken: string, oauthVerifier: string) {
	return await axios.post<UserContext>(`/api/oauth/callback`, { oauthToken, oauthVerifier });
}
