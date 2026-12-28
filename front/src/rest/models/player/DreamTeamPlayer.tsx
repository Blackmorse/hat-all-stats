import PlayerSortingKey from './PlayerSortingKey'
import type { AvatarPart } from './PlayerDetails'

export interface DreamTeamCardPlayer {
    playerSortingKey: PlayerSortingKey | Pick<PlayerSortingKey, 'playerId' | 'firstName' | 'lastName' | 'nationality'>,
    role: string,
    rating: number,
    avatar?: AvatarPart[]
}

interface DreamTeamPlayer extends DreamTeamCardPlayer {
    playerSortingKey: PlayerSortingKey,
    round: number,
    ratingEndOfMatch: number,
}

export default DreamTeamPlayer
