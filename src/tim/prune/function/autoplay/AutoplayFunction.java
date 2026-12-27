package tim.prune.function.autoplay;

import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.TreeSet;

import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import tim.prune.App;
import tim.prune.GenericFunction;
import tim.prune.I18nManager;
import tim.prune.data.Field;
import tim.prune.data.Timestamp;
import tim.prune.data.Track;
import tim.prune.gui.DecimalNumberField;
import tim.prune.gui.GuiGridLayout;
import tim.prune.gui.IconManager;

/**
 * Function to handle the autoplay of a track
 */
public class AutoplayFunction extends GenericFunction
{
	/** Default duration per image/point in seconds */
	private static final double DEFAULT_SECONDS_PER_IMAGE = 2.0;
	/** Dialog */
	private JDialog _dialog = null;
	/** Entry field for number of seconds per image/point */
	private DecimalNumberField _secondsPerImageField = null;
	/** Checkbox for using point timestamps */
	private JCheckBox _useTimestampsCheckbox = null;
	/** Buttons for controlling autoplay */
	private JButton _rewindButton = null, _pauseButton = null, _playButton = null;
	/** Flag for recalculating all the times */
	private boolean _needToRecalculate = true;
	/** Point list */
	private PointList _pointList = null;
	/** Flag to see if we're still running or not */
	private volatile boolean _running = false;
	/** Currently running playback thread */
	private volatile Thread _playThread = null;
	/** Remember the time we started playing */
	private long _startTime = 0L;


	/**
	 * Constructor
	 * @param inApp App object
	 */
	public AutoplayFunction(App inApp) {
		super(inApp);
	}

	@Override
	public String getNameKey() {
		return "function.autoplay";
	}

	/**
	 * Begin the function
	 */
	public void begin()
	{
		if (_dialog == null)
		{
			_dialog = new JDialog(_parentFrame, getName(), true);
			_dialog.setLocationRelativeTo(_parentFrame);
			_dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
			_dialog.getContentPane().add(makeDialogComponents());
			_dialog.pack();
			_dialog.setResizable(false);
			_dialog.addWindowListener(new WindowAdapter() {
				public void windowClosing(WindowEvent e) {
					stopPlayback();
					super.windowClosing(e);
				}
			});
		}
		// Don't select any point
		_app.getTrackInfo().selectPoint(-1);
		// enable buttons
		enableButtons(false, _secondsPerImageField.getValue() > 0.0); // can't pause, can play if valid
		// Disable point checkbox if there aren't any times
		final boolean hasTimes = _app.getTrackInfo().getTrack().hasData(Field.TIMESTAMP);
		_useTimestampsCheckbox.setEnabled(hasTimes);
		if (!hasTimes) {
			_useTimestampsCheckbox.setSelected(false);
		}

		_needToRecalculate = true;
		_dialog.setVisible(true);
	}


	/**
	 * Create dialog components
	 * @return Panel containing all gui elements in dialog
	 */
	private Component makeDialogComponents()
	{
		JPanel dialogPanel = new JPanel();
		dialogPanel.setLayout(new BoxLayout(dialogPanel, BoxLayout.Y_AXIS));
		// Duration panel
		JPanel durationPanel = new JPanel();
		GuiGridLayout grid = new GuiGridLayout(durationPanel);
		grid.add(new JLabel(I18nManager.getText("dialog.autoplay.secondsperimage") + " :"));
		_secondsPerImageField = new DecimalNumberField(false);
		_secondsPerImageField.setValue(DEFAULT_SECONDS_PER_IMAGE);
		_secondsPerImageField.addActionListener(e -> onParamsChanged());
		_secondsPerImageField.getDocument().addDocumentListener(new DocumentListener() {
			public void removeUpdate(DocumentEvent e) {onParamsChanged();}
			public void insertUpdate(DocumentEvent e) {onParamsChanged();}
			public void changedUpdate(DocumentEvent e) {onParamsChanged();}
		});
		grid.add(_secondsPerImageField);
		durationPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
		dialogPanel.add(durationPanel);
		// Checkbox
		_useTimestampsCheckbox = new JCheckBox(I18nManager.getText("dialog.autoplay.usetimestamps"));
		_useTimestampsCheckbox.setAlignmentX(Component.CENTER_ALIGNMENT);
		dialogPanel.add(_useTimestampsCheckbox);
		_useTimestampsCheckbox.addActionListener(e -> onParamsChanged());
		// Button panel
		JPanel buttonPanel = new JPanel();
		buttonPanel.setLayout(new FlowLayout(FlowLayout.CENTER));
		buttonPanel.add(_rewindButton = new JButton(getIconManager().getImageIcon(IconManager.CONTROL_REWIND)));
		_rewindButton.setToolTipText(I18nManager.getText("dialog.autoplay.rewind"));
		_rewindButton.addActionListener(e -> onRewindPressed());
		buttonPanel.add(_pauseButton = new JButton(getIconManager().getImageIcon(IconManager.CONTROL_PAUSE)));
		_pauseButton.setToolTipText(I18nManager.getText("dialog.autoplay.pause"));
		_pauseButton.addActionListener(e -> onPausePressed());
		buttonPanel.add(_playButton = new JButton(getIconManager().getImageIcon(IconManager.CONTROL_PLAY)));
		_playButton.setToolTipText(I18nManager.getText("dialog.autoplay.play"));
		_playButton.addActionListener(e -> onPlayPressed());
		buttonPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
		dialogPanel.add(buttonPanel);
		return dialogPanel;
	}

	/**
	 * Stop any running playback thread promptly
	 */
	private void stopPlayback()
	{
		_running = false;
		Thread thread = _playThread;
		if (thread != null) {
			thread.interrupt();
		}
	}

	/**
	 * React to a change to either the duration or the checkbox
	 */
	private void onParamsChanged()
	{
		onRewindPressed();
		enableButtons(false, _secondsPerImageField.getValue() > 0.0);
		_needToRecalculate = true;
	}

	/**
	 * React to rewind button pressed - stop and go back to the first point
	 */
	private void onRewindPressed()
	{
		stopPlayback();
		enableButtons(false, _secondsPerImageField.getValue() > 0.0);
		if (_pointList != null)
		{
			_pointList.set(0);
			final int pointIndex = _pointList.getCurrentPointIndex();
			if (pointIndex >= 0) {
				_app.getTrackInfo().selectPoint(pointIndex);
			}
		}
	}

	/**
	 * React to pause button pressed - stop scrolling but maintain position
	 */
	private void onPausePressed()
	{
		stopPlayback();
		enableButtons(false, _secondsPerImageField.getValue() > 0.0);
	}

	/**
	 * React to play button being pressed - either start or resume
	 */
	private void onPlayPressed()
	{
		if (_secondsPerImageField.getValue() <= 0.0) {
			return;
		}
		if (_needToRecalculate) {
			recalculateTimes();
		}
		if (_pointList == null || _pointList.isEmpty()) {
			return;
		}
		enableButtons(true, false);
		if (_pointList.isAtStart() || _pointList.isFinished())
		{
			_pointList.set(0);
			_startTime = System.currentTimeMillis();
		}
		else
		{
			// Get current millis from pointList, reset _startTime
			_startTime = System.currentTimeMillis() - _pointList.getCurrentMilliseconds();
		}
		_playThread = new Thread(this::run);
		_playThread.start();
	}

	/**
	 * Recalculate the times using the dialog settings
	 */
	private void recalculateTimes()
	{
		final double secondsPerImage = _secondsPerImageField.getValue();
		if (_useTimestampsCheckbox.isSelected()) {
			_pointList = generatePointListUsingTimes(_app.getTrackInfo().getTrack(), secondsPerImage);
		}
		else {
			_pointList = generatePointListUsingIndexes(_app.getTrackInfo().getTrack().getNumPoints(), secondsPerImage);
		}
		_needToRecalculate = false;
	}

	/**
	 * Enable and disable the pause and play buttons
	 * @param inCanPause true to enable pause button
	 * @param inCanPlay  true to enable play button
	 */
	private void enableButtons(boolean inCanPause, boolean inCanPlay)
	{
		if (_pauseButton != null) {
			_pauseButton.setEnabled(inCanPause);
		}
		if (_playButton != null) {
			_playButton.setEnabled(inCanPlay);
		}
	}

	/**
	 * Generate a points list based just on the point timestamps
	 * (points without timestamps will be ignored)
	 * @param inTrack track object
	 * @param inSecondsPerPoint average number of seconds per image/point
	 * @return PointList object
	 */
	static PointList generatePointListUsingTimes(Track inTrack, double inSecondsPerPoint)
	{
		// Make a Set of all the points with timestamps and sort them
		TreeSet<PointInfo> set = new TreeSet<PointInfo>();
		int numPoints = inTrack.getNumPoints();
		for (int i=0; i<numPoints; i++)
		{
			PointInfo info = new PointInfo(inTrack.getPoint(i), i);
			if (info.getTimestamp() != null) {
				set.add(info);
			}
		}
		// For each point, keep track of the time since the previous time
		Timestamp previousTime = null;
		long trackMillis = 0L;
		// Copy info to point list
		numPoints = set.size();
		PointList list = new PointList(numPoints);
		for (PointInfo info : set)
		{
			if (previousTime != null)
			{
				if (info.getSegmentFlag()) {
					trackMillis += 1000; // just add a second if it's a new segment
				}
				else {
					trackMillis += (info.getTimestamp().getMillisecondsSince(previousTime));
				}
			}
			previousTime = info.getTimestamp();
			list.setPoint(trackMillis, info.getIndex());
		}
		// Now normalize the list so the average interval equals the requested seconds per image
		if (numPoints > 1) {
			list.normalize((numPoints - 1) * inSecondsPerPoint);
		}
		list.set(0);
		return list;
	}


	/**
	 * Generate a points list based just on indexes, ignoring timestamps
	 * @param inNumPoints number of points in track
	 * @param inSecondsPerPoint number of seconds to display each image/point
	 * @return PointList object
	 */
	static PointList generatePointListUsingIndexes(int inNumPoints, double inSecondsPerPoint)
	{
		// simple case, just take all the points in the track
		PointList list = new PointList(inNumPoints);
		// Add each of the points in turn spaced by the configured seconds per image
		for (int i=0; i<inNumPoints; i++) {
			list.setPoint(Math.round(i * inSecondsPerPoint * 1000.0), i);
		}
		list.set(0);
		return list;
	}

	/**
	 * Run method, for scrolling in separate thread
	 */
	public void run()
	{
		final Thread currentThread = Thread.currentThread();
		_running = true;
		final int initialIndex = _pointList.getCurrentPointIndex();
		if (initialIndex >= 0) {
			_app.getTrackInfo().selectPoint(initialIndex);
		}
		while (_running && !_pointList.isFinished())
		{
			_pointList.set(System.currentTimeMillis() - _startTime);
			final int pointIndex = _pointList.getCurrentPointIndex();
			if (pointIndex >= 0) {
				_app.getTrackInfo().selectPoint(pointIndex);
			}
			if (_pointList.isFinished()) {
				break;
			}
			long waitInterval = _pointList.getMillisUntilNextPoint(System.currentTimeMillis() - _startTime);
			if (waitInterval < 20) {waitInterval = 20;}
			try {Thread.sleep(waitInterval);}
			catch (InterruptedException ie) {}
		}
		if (_playThread == currentThread)
		{
			_running = false;
			enableButtons(false, _secondsPerImageField.getValue() > 0.0);
		}
	}
}
