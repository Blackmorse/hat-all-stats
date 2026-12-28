import type { DreamTeamCardPlayer } from '../player/DreamTeamPlayer';
import type { AvatarPart } from '../player/PlayerDetails';

export type ClubDreamTeamCategory = 'performers' | 'goalMachines' | 'legends';

export default interface ClubDreamTeamCandidate {
    player: DreamTeamCardPlayer;
    value: number;
    avatar: AvatarPart[];
}
