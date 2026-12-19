import './App.css';
import { Route, BrowserRouter as Router, Routes } from 'react-router-dom'
import League from './league/League'
import DivisionLevel from './divisionlevel/DivisionLevel'
import LeagueUnit from './leagueunit/LeagueUnit'
import Team from './team/Team'
import World from './world/World';
import AboutLayout from './world/AboutLayout'
import { Login } from './login/Login'
import CookieWidget from './CookieWidget'
import LeagueRedirect from './common/redirect/LeagueRedirect'
import LeagueUnitRedirect from './common/redirect/LeagueUnitRedirect'
import TeamRedirect from './common/redirect/TeamRedirect'
import './main.css'
import Player from './player/Player';
import ChatbotLayout from './chatbot/ChatbotLayout';
import { createContext, useEffect, useState } from 'react';
import { UserContext } from './rest/models/UserContext';
import { userContext } from './rest/clients/AuthClient';

// undefined while the user context is still loading, null when the user is not logged in
export const AuthContext = createContext<UserContext | null | undefined>(undefined)

function App() {
  const [auth, setAuth] = useState<UserContext | null | undefined>(undefined)

  useEffect(() => {
    const requestToken = localStorage.getItem("request_token")
    if (!requestToken) {
      setAuth(null)
      return
    }
    userContext(requestToken).then(context => {
      if (context.status === 200) {
        setAuth(context.data)
      } else {
        setAuth(null)
      }
    }).catch(() => setAuth(null))
  }, [])

  return (<>
      <AuthContext value={auth}>
    <Router>
      <Routes>
        <Route path="/" element={<AboutLayout />} />
        <Route path="/about" element={<AboutLayout />} />
        <Route path="/login" element={<Login />} />
        <Route path="/worldOverview" element={<World />} />
        <Route path="/league" element={<LeagueRedirect />} />
        <Route path="/league/:leagueId" element={<League />} />
        <Route path="/league/:leagueId/divisionLevel/:divisionLevel" element={<DivisionLevel />} />
        <Route path="/leagueLevelUnit" element={<LeagueUnitRedirect />} />
        <Route path="/leagueUnit/:leagueUnitId" element={<LeagueUnit />} />
        <Route path="/team/teamOverview" element={<TeamRedirect />} />
        <Route path="/team/:teamId" element={<Team />} />
        <Route path="/player/:playerId" element={<Player />} />
        <Route path="/chatbot" element={<ChatbotLayout />} />
      </Routes>
    </Router>
    <CookieWidget />
    </AuthContext>
  </>
  );
}

export default App;
