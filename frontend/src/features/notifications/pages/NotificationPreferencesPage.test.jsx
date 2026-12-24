import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { apiClient } from '../../../services/apiClient.js';
import NotificationPreferencesPage from './NotificationPreferencesPage.jsx';

const allOn = {
  ENROLLMENT_CONFIRMED: true,
  ENROLLMENT_REJECTED: true,
  ASSESSMENT_GRADED: true,
  COURSE_ARCHIVED: true,
  REVIEW_POSTED: true,
};

function deferred() {
  let resolve;
  let reject;
  const promise = new Promise((res, rej) => {
    resolve = res;
    reject = rej;
  });
  return { promise, resolve, reject };
}

afterEach(() => jest.restoreAllMocks());

it('shows one checkbox per notification type with the saved state', async () => {
  render(
    <NotificationPreferencesPage
      loadPreferences={() => Promise.resolve({ ...allOn, REVIEW_POSTED: false })}
      savePreference={jest.fn()}
    />,
  );

  expect(await screen.findByRole('checkbox', { name: /Enrollment confirmed/ })).toBeChecked();
  expect(screen.getByRole('checkbox', { name: /New review on my course/ })).not.toBeChecked();
  expect(screen.getAllByRole('checkbox')).toHaveLength(5);
});

it('saves only the type that changed and shows the result from the server', async () => {
  const user = userEvent.setup();
  const savePreference = jest.fn().mockResolvedValue({ ...allOn, ASSESSMENT_GRADED: false });
  render(
    <NotificationPreferencesPage
      loadPreferences={() => Promise.resolve(allOn)}
      savePreference={savePreference}
    />,
  );

  await user.click(await screen.findByRole('checkbox', { name: /Assessment graded/ }));

  expect(savePreference).toHaveBeenCalledWith({ ASSESSMENT_GRADED: false });
  expect(await screen.findByText('Preferences saved.')).toBeVisible();
  expect(screen.getByRole('checkbox', { name: /Assessment graded/ })).not.toBeChecked();
});

it('locks the list while a change is saving and keeps the old value if it fails', async () => {
  const user = userEvent.setup();
  const save = deferred();
  render(
    <NotificationPreferencesPage
      loadPreferences={() => Promise.resolve(allOn)}
      savePreference={() => save.promise}
    />,
  );

  const graded = await screen.findByRole('checkbox', { name: /Assessment graded/ });
  await user.click(graded);
  expect(screen.getByRole('checkbox', { name: /Course archived/ })).toBeDisabled();

  save.reject(new Error('Save failed'));

  expect(await screen.findByRole('alert')).toHaveTextContent('Could not save that change');
  expect(screen.getByRole('checkbox', { name: /Assessment graded/ })).toBeChecked();
  expect(screen.getByRole('checkbox', { name: /Course archived/ })).toBeEnabled();
});

it('shows an error when the settings cannot be loaded', async () => {
  render(
    <NotificationPreferencesPage
      loadPreferences={() => Promise.reject(new Error('Load failed'))}
      savePreference={jest.fn()}
    />,
  );

  expect(await screen.findByRole('alert')).toHaveTextContent('Your notification settings are unavailable.');
  expect(screen.queryByRole('checkbox')).not.toBeInTheDocument();
});

it('treats a response missing a type as unavailable', async () => {
  const { REVIEW_POSTED, ...partial } = allOn;
  render(
    <NotificationPreferencesPage
      loadPreferences={() => Promise.resolve(partial)}
      savePreference={jest.fn()}
    />,
  );

  expect(await screen.findByRole('alert')).toHaveTextContent('unavailable');
});

it('calls the M6 preferences endpoints by default', async () => {
  const user = userEvent.setup();
  const get = jest.spyOn(apiClient, 'get').mockResolvedValue(allOn);
  const put = jest.spyOn(apiClient, 'put').mockResolvedValue({ ...allOn, COURSE_ARCHIVED: false });
  render(<NotificationPreferencesPage />);

  await user.click(await screen.findByRole('checkbox', { name: /Course archived/ }));

  expect(get).toHaveBeenCalledWith('/notifications/preferences');
  expect(put).toHaveBeenCalledWith('/notifications/preferences', { COURSE_ARCHIVED: false });
});
