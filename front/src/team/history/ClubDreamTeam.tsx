import { useEffect, useState } from 'react';
import { Form } from 'react-bootstrap';
import { useTranslation } from 'react-i18next';
import DreamTeamLineup from '../../common/pages/dreamteam/DreamTeamLineup';
import { LoadingEnum } from '../../common/enums/LoadingEnum';
import Blur from '../../common/widgets/Blur';
import Bot from '../../common/widgets/Bot';
import { getClubDreamTeam } from '../../rest/clients/TeamStatsClient';
import type ClubDreamTeamCandidate from '../../rest/models/team/ClubDreamTeamCandidate';
import type { ClubDreamTeamCategory } from '../../rest/models/team/ClubDreamTeamCandidate';

const categories: ClubDreamTeamCategory[] = ['performers', 'goalMachines', 'legends'];

export default function ClubDreamTeam({ teamId }: { teamId: number }) {
    const { t, i18n } = useTranslation();
    const [category, setCategory] = useState<ClubDreamTeamCategory>('performers');
    const [request, setRequest] = useState(0);
    const [result, setResult] = useState<{
        teamId: number;
        category: ClubDreamTeamCategory;
        request: number;
        loading: LoadingEnum;
        candidates?: ClubDreamTeamCandidate[];
    }>();

    useEffect(() => {
        let active = true;
        getClubDreamTeam(teamId, category, (loading, candidates) => {
            if (active) setResult({ teamId, category, request, loading, candidates });
        });
        return () => { active = false; };
    }, [teamId, category, request]);

    const current = result?.teamId === teamId && result.category === category && result.request === request
        ? result : undefined;
    const loading = current?.loading ?? LoadingEnum.LOADING;
    const players = current?.candidates?.map(({ player, value, avatar }) => ({ ...player, value, avatar })) ?? [];
    const countKey = category === 'legends' ? 'hall_of_fame.legend.value' : 'hall_of_fame.goalMachine.value';
    const numberFormat = new Intl.NumberFormat(i18n.resolvedLanguage);

    return <section className="mt-4 border-top pt-3" aria-labelledby="club-dream-team">
        <h2 id="club-dream-team" className="h4 mb-1">{t('club_dream_team.title')}</h2>
        <p className="text-secondary mb-3">{t('club_dream_team.description')}</p>
        <Form.Select size="sm" className="w-auto mb-3 ms-auto" aria-label={t('club_dream_team.ranking')}
            value={category} onChange={event => {
                setCategory(event.target.value as ClubDreamTeamCategory);
                setRequest(previous => previous + 1);
            }}>
            {categories.map(option =>
                <option key={option} value={option}>{t(`club_dream_team.${option}`)}</option>
            )}
        </Form.Select>
        <div className="position-relative" style={{ minHeight: 80 }}>
            <Blur loadingState={loading} updateCallback={() => setRequest(previous => previous + 1)} />
            {loading === LoadingEnum.BOT && <Bot />}
            {loading === LoadingEnum.OK && players.length === 0 && <p className="mb-0">{t('hall_of_fame.empty')}</p>}
            <div hidden={!players.length}>
                <DreamTeamLineup
                    players={players}
                    hideClubInfo
                    playerStat={category === 'performers' ? undefined
                        : player => t(countKey, { value: numberFormat.format(player.value) })}
                />
            </div>
        </div>
    </section>;
}
