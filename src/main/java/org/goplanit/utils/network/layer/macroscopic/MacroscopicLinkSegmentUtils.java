package org.goplanit.utils.network.layer.macroscopic;

import org.goplanit.utils.graph.directed.EdgeSegment;
import org.goplanit.utils.mode.Mode;
import org.goplanit.utils.mode.TrackModeType;

import java.util.function.Predicate;

/**
 * Utilities for macroscopic link segments
 *
 * @author markr
 *
 */
public class MacroscopicLinkSegmentUtils {

  /** Default constructor. */
  public MacroscopicLinkSegmentUtils() {
  }

  /**
   * Verify whether a link segment belongs exclusively to the network of a single track type, i.e. every mode it
   * grants access to propagates over that track type.
   * <p>
   * Exclusivity is required, not mere presence: a segment permitting both a road and a rail mode, typically a tram in
   * a street, is part of both networks at once, so it conforms to neither on its own. Requiring all modes to agree
   * means such shared infrastructure matches no track type, and any per track type processing leaves it alone. That is
   * the safe outcome: claiming it for one network would let that network's pruning remove infrastructure the other
   * still depends on.
   * </p>
   *
   * @param linkSegment to verify, may be null
   * @param trackType the track type all allowed modes must propagate over
   * @return true when the segment has a type granting access to at least one mode and every such mode is of the
   *         given track type, false otherwise
   */
  public static boolean isExclusivelyOfTrackType(
      final MacroscopicLinkSegment linkSegment, final TrackModeType trackType) {
    if (linkSegment == null || !linkSegment.hasLinkSegmentType()) {
      /* without a type there is no mode information to judge the segment on */
      return false;
    }
    return isExclusivelyOfTrackType(linkSegment.getLinkSegmentType(), trackType);
  }

  /**
   * Verify whether a link segment type belongs exclusively to the network of a single track type, i.e. every mode
   * it grants access to propagates over that track type. See
   * {@link #isExclusivelyOfTrackType(MacroscopicLinkSegment, TrackModeType)} for why exclusivity is required
   * rather than mere presence.
   *
   * @param linkSegmentType to verify, may be null
   * @param trackType the track type all allowed modes must propagate over
   * @return true when the type grants access to at least one mode and every such mode is of the given track type,
   *         false otherwise
   */
  public static boolean isExclusivelyOfTrackType(
      final MacroscopicLinkSegmentType linkSegmentType, final TrackModeType trackType) {
    return isExclusivelyOfModeMatching(linkSegmentType,
        mode -> mode.hasPhysicalFeatures() && mode.getPhysicalFeatures().getTrackType() == trackType);
  }

  /**
   * Verify whether every mode a link segment type grants access to meets the condition, for example that a type is
   * for train or metro only
   *
   * @param linkSegmentType to verify, may be null
   * @param condition every allowed mode must meet
   * @return true when the type grants access to at least one mode and every such mode meets the condition, false
   *         otherwise
   */
  public static boolean isExclusivelyOfModeMatching(
      final MacroscopicLinkSegmentType linkSegmentType, final Predicate<Mode> condition) {
    if (linkSegmentType == null) {
      return false;
    }

    var allowedModes = linkSegmentType.getAllowedModes();
    if (allowedModes == null || allowedModes.isEmpty()) {
      /* guard against an empty set matching every condition vacuously, which would make a type without any mode
       * access qualify for all of them at once, such as every track type */
      return false;
    }

    return allowedModes.stream().allMatch(condition);
  }

  /**
   * Create a predicate selecting only those edge segments that are macroscopic link segments belonging exclusively
   * to the network of the given track type, see
   * {@link #isExclusivelyOfTrackType(MacroscopicLinkSegment, TrackModeType)}.
   * <p>
   * A {@code Predicate<EdgeSegment>}, so it can be handed straight to the graph level utilities that identify
   * subgraphs, which work on the untyped graph and so only know edge segments. Any segment that is not a macroscopic
   * link segment is rejected.
   * </p>
   *
   * @param trackType the track type all allowed modes must propagate over
   * @return predicate to use
   */
  public static Predicate<EdgeSegment> exclusivelyOfTrackType(final TrackModeType trackType) {
    return edgeSegment -> edgeSegment instanceof MacroscopicLinkSegment &&
        isExclusivelyOfTrackType((MacroscopicLinkSegment) edgeSegment, trackType);
  }

}
