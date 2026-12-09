import { Route, Routes } from 'react-router-dom'
import Header from './components/Header.jsx'
import { BottomNav } from './components/SideNav.jsx'
import BetSlip from './components/BetSlip.jsx'
import BetUpdateStream from './components/BetUpdateStream.jsx'
import NotificationPoller from './components/NotificationPoller.jsx'
import Feed from './pages/Feed.jsx'
import MarketDetail from './pages/MarketDetail.jsx'
import Auth from './pages/Auth.jsx'
import CreateMarket from './pages/CreateMarket.jsx'
import Portfolio from './pages/Portfolio.jsx'
import Leaderboard from './pages/Leaderboard.jsx'
import EvidenceReview from './pages/EvidenceReview.jsx'

export default function App() {
  return (
    <div className="app-shell">
      <Header />
      <main className="main-content" id="main-content">
        <Routes>
          <Route path="/" element={<Feed />} />
          <Route path="/auth" element={<Auth />} />
          <Route path="/market/:id" element={<MarketDetail />} />
          <Route path="/create" element={<CreateMarket />} />
          <Route path="/portfolio" element={<Portfolio />} />
          <Route path="/leaderboard" element={<Leaderboard />} />
          <Route path="/evidence-review" element={<EvidenceReview />} />
        </Routes>
      </main>
      <BottomNav />
      <BetSlip />
      <BetUpdateStream />
      <NotificationPoller />
      <div className="crt-overlay" aria-hidden="true" />
    </div>
  )
}
