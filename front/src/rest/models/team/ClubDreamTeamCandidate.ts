import type DreamTeamPlayer from '../player/DreamTeamPlayer';
import type { AvatarPart } from '../player/PlayerDetails';

export type ClubDreamTeamCategory = 'performers' | 'goalMachines' | 'legends';

export default interface ClubDreamTeamCandidate {
    player: DreamTeamPlayer;
    category: ClubDreamTeamCategory;
    value: number;
    avatar: AvatarPart[];
}
