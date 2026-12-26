import ax from 'axios';
import { DonationsProgress } from '../models/DonationsProgress';

const axios = ax.create({ baseURL: import.meta.env.VITE_HATTID_SERVER_URL })

// Resolves to undefined when Buy Me a Coffee isn't configured on the server (204)
export async function monthDonations(): Promise<DonationsProgress | undefined> {
	const response = await axios.get<DonationsProgress>(`/api/donations/month`)
	return response.status === 200 ? response.data : undefined
}
