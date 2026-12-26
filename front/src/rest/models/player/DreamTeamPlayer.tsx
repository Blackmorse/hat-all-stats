import PlayerSortingKey from './PlayerSortingKey'
import type { AvatarPart } from './PlayerDetails'

interface DreamTeamPlayer {
    playerSortingKey: PlayerSortingKey,
    round: number,
    role: string,
    rating: number,
    ratingEndOfMatch: number,
    avatar?: AvatarPart[]
}

export default DreamTeamPlayer
