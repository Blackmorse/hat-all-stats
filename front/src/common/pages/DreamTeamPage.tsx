import type { JSX } from 'react';
import { Card } from 'react-bootstrap';
import { Translation } from 'react-i18next';
import LevelDataProps, { LevelDataPropsWrapper } from '../LevelDataProps';
import { LoadingEnum } from '../enums/LoadingEnum';
import { PagesEnum } from '../enums/PagesEnum';
import DreamTeamPlayer from '../../rest/models/player/DreamTeamPlayer';
import { getDreamTeam } from '../../rest/Client';
import { StatsType, StatsTypeEnum } from '../../rest/models/StatisticsParameters';
import StatsTypeSelector from '../selectors/StatsTypeSelector';
import SeasonSelector from '../selectors/SeasonSelector';
import ExecutableComponent from '../sections/ExecutableComponent';
import Section, { SectionState } from '../sections/Section';
import DreamTeamLineup from './dreamteam/DreamTeamLineup';

interface State {
    dreamTeamPlayers?: DreamTeamPlayer[];
}

interface Request {
    statsType: StatsType;
    season: number;
}

class DreamTeamPageBase<Props extends LevelDataProps>
    extends ExecutableComponent<LevelDataPropsWrapper<LevelDataProps>, State & SectionState, DreamTeamPlayer[], Request> {
    constructor(props: LevelDataPropsWrapper<Props>) {
        super(props);
        this.state = {
            loadingState: LoadingEnum.OK,
            dataRequest: {
                statsType: { statType: StatsTypeEnum.ROUND, roundNumber: props.levelDataProps.currentRound() },
                season: props.levelDataProps.currentSeason(),
            },
            collapsed: false,
        };
    }

    executeDataRequest(dataRequest: Request, callback: (loadingState: LoadingEnum, result?: DreamTeamPlayer[]) => void) {
        getDreamTeam(this.props.levelDataProps.createLevelRequest(), dataRequest.season, dataRequest.statsType, 'rating', callback);
    }

    stateFromResult(result?: DreamTeamPlayer[]): State & SectionState {
        return {
            dreamTeamPlayers: result ?? this.state.dreamTeamPlayers,
            collapsed: this.state.collapsed,
        };
    }

    renderSection(): JSX.Element {
        const { dreamTeamPlayers, dataRequest } = this.state;
        if (!dreamTeamPlayers) return <></>;

        const { levelDataProps, showCountryFlags } = this.props;
        const { season, statsType } = dataRequest;
        return <Translation>{t => <Card className="mt-3 shadow">
            <Card.Header className="lead">{t(PagesEnum.DREAM_TEAM)}</Card.Header>
            <Card.Body>
                <DreamTeamLineup players={dreamTeamPlayers} showCountryFlags={showCountryFlags}
                    controls={<>
                        <SeasonSelector currentSeason={season}
                            seasonOffset={levelDataProps.levelData.seasonOffset}
                            seasons={levelDataProps.seasons()}
                            callback={nextSeason => {
                                const rounds = levelDataProps.rounds(nextSeason);
                                this.updateWithRequest({
                                    season: nextSeason,
                                    statsType: { statType: StatsTypeEnum.ROUND, roundNumber: rounds[rounds.length - 1] },
                                });
                            }} />
                        <StatsTypeSelector rounds={levelDataProps.rounds(season)}
                            statsTypes={[StatsTypeEnum.ROUND, StatsTypeEnum.ACCUMULATE]}
                            selectedStatType={statsType}
                            onChanged={nextStatsType => this.updateWithRequest({ season, statsType: nextStatsType })} />
                    </>}
                />
            </Card.Body>
        </Card>}</Translation>;
    }
}

const DreamTeamPage = Section(DreamTeamPageBase, () => 'menu.dream_team');
export default DreamTeamPage;
