import { act, renderHook } from '@testing-library/react-native';
import { useQueuedAlerts } from '../useQueuedAlerts';

// The example workspace has its own React copy; use the renderer's copy in Jest.
jest.mock('react', () => jest.requireActual('../../../node_modules/react'));

describe('useQueuedAlerts', () => {
  it('shows every queued native event after repeated dismissals', () => {
    const { result } = renderHook(useQueuedAlerts);

    act(() => {
      result.current.queueAlert('Init', 'ready');
      result.current.queueAlert('Banner', 'loaded');
      result.current.queueAlert('Interstitial', 'loaded');
      result.current.queueAlert('Interstitial', 'closed');
    });

    expect(result.current.activeAlert).toEqual({
      title: 'Init',
      message: 'ready',
    });
    for (const message of ['loaded', 'loaded', 'closed']) {
      act(() => result.current.dismissAlert());
      expect(result.current.activeAlert?.message).toBe(message);
    }

    act(() => result.current.dismissAlert());
    expect(result.current.activeAlert).toBeNull();

    act(() =>
      result.current.queueAlert('Rewarded', 'loaded after queue emptied')
    );
    expect(result.current.activeAlert?.title).toBe('Rewarded');
  });
});
