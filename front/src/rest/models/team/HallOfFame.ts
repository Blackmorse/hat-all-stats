import type { AvatarPart } from '../player/PlayerDetails';

export type HallOfFameCategory = 'legend' | 'goalMachine' | 'starPerformer';

export interface HallOfFameEntry {
    category: HallOfFameCategory;
    value: number;
    matchId?: number;
    matchDate?: string;
    position?: string;
    player: {
        playerId: number;
        firstName: string;
        lastName: string;
        age: number;
        teamId: number;
        teamName: string;
        nationality: number;
        avatar: AvatarPart[];
        status: 'Active' | 'Inactive' | 'Unavailable';
        observedOn?: string;
    };
}
