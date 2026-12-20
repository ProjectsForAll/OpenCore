package gg.drak.opencore.votes;

import com.vexsoftware.votifier.model.Vote;
import com.vexsoftware.votifier.model.VotifierEvent;
import lombok.RequiredArgsConstructor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/**
 * The only class that references Votifier's API, which NuVotifier and its forks (such as
 * azuvotifier) share. Loaded only when a Votifier plugin is present. The event is
 * asynchronous on Folia.
 */
@RequiredArgsConstructor
final class VotifierHook implements Listener {
    private final VotesModule votes;

    @EventHandler
    public void onVote(VotifierEvent event) {
        Vote vote = event.getVote();
        votes.receive(vote.getUsername(), vote.getServiceName());
    }
}
